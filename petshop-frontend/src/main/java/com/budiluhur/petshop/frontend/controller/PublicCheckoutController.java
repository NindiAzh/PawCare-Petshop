package com.budiluhur.petshop.frontend.controller;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.budiluhur.petshop.frontend.model.CartSession;
import com.budiluhur.petshop.frontend.model.CheckoutForm;
import com.budiluhur.petshop.frontend.model.SalesOrderResponse;
import com.budiluhur.petshop.frontend.model.PaymentResponse;
import com.budiluhur.petshop.frontend.process.PaymentProcess;
import com.budiluhur.petshop.frontend.process.CartProcess;
import com.budiluhur.petshop.frontend.process.SalesOrderProcess;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
public class PublicCheckoutController {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String VIEW = "public/checkout";
    private final CartProcess cartProcess;
    private final SalesOrderProcess orderProcess;
    private final PaymentProcess payments;

    public PublicCheckoutController(CartProcess cartProcess, SalesOrderProcess orderProcess,
            PaymentProcess payments) {
        this.cartProcess = cartProcess;
        this.orderProcess = orderProcess;
        this.payments = payments;
    }
    @ModelAttribute
    public void preventCache(HttpServletResponse response) { response.setHeader("Cache-Control", "no-store"); }
    @InitBinder("checkoutForm")
    public void bind(WebDataBinder binder) {
        binder.setAllowedFields("customerName", "customerPhone", "fulfillmentType", "deliveryAddress", "notes");
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping("/checkout")
    public String form(Model model, HttpSession session, HttpServletResponse response) {
        synchronized (session) {
            CartSession cart = CartSession.get(session);
            CheckoutForm form = cart.getPending() == null ? new CheckoutForm() : formFrom(cart.getPending());
            render(form, cart, model, response);
            return VIEW;
        }
    }
    @PostMapping("/checkout")
    public String checkout(@Valid @ModelAttribute("checkoutForm") CheckoutForm form, BindingResult errors,
            Model model, HttpSession session, HttpServletResponse response, RedirectAttributes redirect) {
        synchronized (session) {
            CartSession cart = CartSession.get(session);
            if (cart.getPending() != null) {
                render(formFrom(cart.getPending()), cart, model, response);
                response.setStatus(409);
                model.addAttribute("errorMessage", "Periksa hasil checkout sebelumnya sebelum membuat pesanan baru.");
                return VIEW;
            }
            if (cart.getQuantities().isEmpty() && cart.getLastOrderId() != null) return "redirect:/orders/" + cart.getLastOrderId();
            CartProcess.View view = render(form, cart, model, response);
            if ("DELIVERY".equals(form.getFulfillmentType()) && (form.getDeliveryAddress() == null || form.getDeliveryAddress().length() < 10)) {
                errors.rejectValue("deliveryAddress", "address", "Alamat pengantaran wajib diisi, minimal 10 karakter.");
            }
            if (view == null) return VIEW;
            if (cart.getQuantities().isEmpty()) errors.reject("cart.empty", "Keranjang masih kosong.");
            if (view.blocked()) errors.reject("cart.unavailable", "Ada produk yang tidak tersedia. Perbaiki keranjang terlebih dahulu.");
            if (errors.hasErrors()) {
                response.setStatus(400);
                model.addAttribute("fieldErrors", OrderUiErrors.fields(errors));
                return VIEW;
            }
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            String token = HexFormat.of().formatHex(bytes);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("checkoutToken", token);
            payload.put("customerName", form.getCustomerName());
            payload.put("customerPhone", form.getCustomerPhone());
            payload.put("fulfillmentType", form.getFulfillmentType());
            payload.put("deliveryAddress", "DELIVERY".equals(form.getFulfillmentType()) ? form.getDeliveryAddress() : null);
            payload.put("notes", form.getNotes());
            payload.put("items", cart.getQuantities().entrySet().stream()
                    .map(e -> Map.of("productId", e.getKey(), "quantity", e.getValue())).toList());
            CartSession.Attempt attempt = new CartSession.Attempt(token, Collections.unmodifiableMap(payload));
            cart.setPending(attempt);
            return sendAttempt(attempt, cart, model, response, redirect);
        }
    }
    @PostMapping("/checkout/recover")
    public String recover(Model model, HttpSession session, HttpServletResponse response, RedirectAttributes redirect) {
        synchronized (session) {
            CartSession cart = CartSession.get(session);
            CartSession.Attempt attempt = cart.getPending();
            if (attempt == null) return cart.getLastOrderId() == null ? "redirect:/cart" : "redirect:/orders/" + cart.getLastOrderId();
            try {
                SalesOrderResponse order = orderProcess.findByToken(attempt.token());
                cart.complete(order, attempt.token());
                return "redirect:/orders/" + order.id();
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().value() == 404) return sendAttempt(attempt, cart, model, response, redirect);
                if (ex.getStatusCode().value() == 410) return deletedAttempt(cart, redirect);
                render(formFrom(attempt), cart, model, response);
                model.addAttribute("errorMessage", OrderUiErrors.message(ex));
            } catch (RestClientException ex) {
                render(formFrom(attempt), cart, model, response);
                model.addAttribute("errorMessage", "Hasil checkout masih belum dapat diperiksa. Pilihan pesanan disimpan di sesi ini.");
            }
            response.setStatus(502);
            return VIEW;
        }
    }
    @GetMapping("/orders/{id}")
    public String receipt(@PathVariable("id") Long id, Model model, HttpSession session, HttpServletResponse response) {
        synchronized (session) {
            CartSession cart = CartSession.get(session);
            CartSession.OrderAccess access = cart.getOrders().get(id);
            model.addAttribute("order", null);
            model.addAttribute("payment", null);
            if (access == null) {
                response.setStatus(404);
                model.addAttribute("errorMessage", "Pesanan tidak tersedia pada sesi ini. Buka dari Keranjang pada browser yang digunakan saat checkout.");
                return "public/order";
            }
            try {
                try { model.addAttribute("payment", payments.getOrder(id, access.token())); }
                catch (RestClientResponseException ex) { if (ex.getStatusCode().value() != 404) throw ex; }
                model.addAttribute("order", orderProcess.getPublicOrder(id, access.token()));
            }
            catch (RestClientException ex) {
                response.setStatus(OrderUiErrors.readStatus(ex));
                model.addAttribute("errorMessage", OrderUiErrors.message(ex));
            }
            return "public/order";
        }
    }
    @GetMapping("/orders/{id}/payment-status")
    @ResponseBody
    public ResponseEntity<?> paymentStatus(@PathVariable("id") Long id, HttpSession session) {
        synchronized (session) {
            CartSession.OrderAccess access = CartSession.get(session).getOrders().get(id);
            if (access == null) return ResponseEntity.status(404).body(Map.of("message", "Sesi pesanan tidak ditemukan."));
            try { return ResponseEntity.ok(payments.getOrder(id, access.token())); }
            catch (RestClientException ex) { return ResponseEntity.status(OrderUiErrors.readStatus(ex)).body(Map.of("message", OrderUiErrors.message(ex))); }
        }
    }
    @PostMapping("/orders/{id}/payment")
    public String payment(@PathVariable("id") Long id,
            @RequestParam(name = "paymentNumber", defaultValue = "") String paymentNumber,
            HttpSession session, RedirectAttributes redirect) {
        synchronized (session) {
            CartSession.OrderAccess access = CartSession.get(session).getOrders().get(id);
            if (access == null) {
                redirect.addFlashAttribute("errorMessage", "Pesanan tidak tersedia pada sesi ini.");
            } else {
                try {
                    PaymentResponse result = payments.payOrder(id, access.token(), paymentNumber);
                    redirect.addFlashAttribute("PAID".equals(result.status()) ? "successMessage" : "errorMessage",
                            "PAID".equals(result.status()) ? "Pembayaran tercatat. Pesanan masuk ke antrean admin."
                                    : "Waktu pembayaran sudah habis atau transaksi dibatalkan. Buat pesanan baru bila masih ingin berbelanja.");
                } catch (RestClientException ex) { redirect.addFlashAttribute("errorMessage", OrderUiErrors.message(ex)); }
            }
        }
        return "redirect:/orders/" + id;
    }

    private String sendAttempt(CartSession.Attempt attempt, CartSession cart, Model model,
            HttpServletResponse response, RedirectAttributes redirect) {
        try {
            SalesOrderResponse order = orderProcess.checkout(attempt.payload());
            cart.complete(order, attempt.token());
            redirect.addFlashAttribute("successMessage", "Pesanan berhasil dibuat. Selesaikan pembayaran sebelum batas waktunya.");
            return "redirect:/orders/" + order.id();
        } catch (RestClientException ex) {
            if (ex instanceof RestClientResponseException rest && rest.getStatusCode().value() == 410) return deletedAttempt(cart, redirect);
            boolean definite = ex instanceof RestClientResponseException rest
                    && SetSupport.CHECKOUT_REJECTIONS.contains(rest.getStatusCode().value());
            if (definite) cart.setPending(null);
            render(formFrom(attempt), cart, model, response);
            model.addAttribute("errorMessage", OrderUiErrors.message(ex));
            response.setStatus(definite ? 400 : 502);
            return VIEW;
        }
    }
    private CartProcess.View render(CheckoutForm form, CartSession cart, Model model, HttpServletResponse response) {
        model.addAttribute("checkoutForm", form);
        model.addAttribute("fieldErrors", Map.of());
        model.addAttribute("cartLines", List.of());
        model.addAttribute("cartSubtotal", BigDecimal.ZERO);
        model.addAttribute("deliveryFee", BigDecimal.ZERO);
        model.addAttribute("estimatedTotal", BigDecimal.ZERO);
        model.addAttribute("pickupFee", BigDecimal.ZERO);

        model.addAttribute("saveUncertain", cart.getPending() != null);
        model.addAttribute("pendingCheckout", cart.getPending() != null);
        model.addAttribute("checkoutDisabled", true);
        try {
            CartProcess.View view = cartProcess.read(cart);
            SalesOrderProcess.Options options = orderProcess.getOptions();
            model.addAttribute("cartLines", view.lines());
            model.addAttribute("cartSubtotal", view.subtotal());
            model.addAttribute("deliveryFee", options.deliveryFee());
            model.addAttribute("estimatedTotal", view.subtotal().add("DELIVERY".equals(form.getFulfillmentType()) ? options.deliveryFee() : BigDecimal.ZERO));
            model.addAttribute("checkoutDisabled", view.lines().isEmpty() || view.blocked() || cart.getPending() != null);
            return view;
        } catch (RestClientException ex) {
            model.addAttribute("errorMessage", "Produk atau ongkir belum dapat dimuat. Coba lagi setelah koneksi backend pulih.");
            response.setStatus(502);
            return null;
        }
    }
    private CheckoutForm formFrom(CartSession.Attempt attempt) {
        CheckoutForm form = new CheckoutForm();
        form.setCustomerName((String) attempt.payload().get("customerName"));
        form.setCustomerPhone((String) attempt.payload().get("customerPhone"));
        form.setFulfillmentType((String) attempt.payload().get("fulfillmentType"));
        form.setDeliveryAddress((String) attempt.payload().get("deliveryAddress"));
        form.setNotes((String) attempt.payload().get("notes"));
        return form;
    }
    private String deletedAttempt(CartSession cart, RedirectAttributes redirect) {
        cart.getQuantities().clear();
        cart.setPending(null);
        redirect.addFlashAttribute("errorMessage", "Pesanan dari checkout ini sudah dihapus oleh admin. Pesanan tidak dibuat ulang.");
        return "redirect:/cart";
    }
    private static final class SetSupport {
        private static final java.util.Set<Integer> CHECKOUT_REJECTIONS = java.util.Set.of(400, 401, 403, 422);
    }
}