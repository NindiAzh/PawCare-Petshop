package com.budiluhur.petshop.frontend.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.budiluhur.petshop.frontend.model.CartSession;
import com.budiluhur.petshop.frontend.model.ProductResponse;
import com.budiluhur.petshop.frontend.process.CartProcess;
import com.budiluhur.petshop.frontend.process.ProductProcess;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/cart")
public class PublicCartController {

    private final CartProcess cartProcess;
    private final ProductProcess productProcess;

    public PublicCartController(
            CartProcess cartProcess,
            ProductProcess productProcess) {

        this.cartProcess = cartProcess;
        this.productProcess = productProcess;
    }

    @ModelAttribute
    public void preventCache(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
    }

    @GetMapping
    public String show(
            Model model,
            HttpSession session,
            HttpServletResponse response) {

        synchronized (session) {
            CartSession cart = CartSession.get(session);

            model.addAttribute("cartLines", List.of());
            model.addAttribute("cartSubtotal", BigDecimal.ZERO);
            model.addAttribute("cartCount", 0);
            model.addAttribute("cartBlocked", true);
            model.addAttribute("loadFailed", false);
            model.addAttribute(
                "pendingCheckout",
                cart.getPending() != null
            );
            model.addAttribute("orderHistory", cart.orderLinks());

            try {
                CartProcess.View view = cartProcess.read(cart);

                model.addAttribute("cartLines", view.lines());
                model.addAttribute("cartSubtotal", view.subtotal());
                model.addAttribute("cartCount", view.count());
                model.addAttribute(
                    "cartBlocked",
                    view.blocked() || cart.getPending() != null
                );
            } catch (RestClientException exception) {
                model.addAttribute("loadFailed", true);
                model.addAttribute(
                    "errorMessage",
                    "Keranjang belum dapat dimuat. "
                    + "Data pilihan tetap tersimpan di sesi ini."
                );
                response.setStatus(502);
            }

            return "public/cart";
        }
    }

    @PostMapping("/add")
    public String add(
            @RequestParam("productId") Long productId,
            @RequestParam(
                name = "quantity",
                defaultValue = "1"
            ) Integer quantity,
            HttpSession session,
            RedirectAttributes redirect) {

        return change(productId, quantity, true, session, redirect);
    }

    @PostMapping("/update")
    public String update(
            @RequestParam("productId") Long productId,
            @RequestParam("quantity") Integer quantity,
            HttpSession session,
            RedirectAttributes redirect) {

        return change(productId, quantity, false, session, redirect);
    }

    @PostMapping("/remove")
    public String remove(
            @RequestParam("productId") Long productId,
            HttpSession session,
            RedirectAttributes redirect) {

        synchronized (session) {
            CartSession cart = CartSession.get(session);

            if (cart.getPending() != null) {
                redirect.addFlashAttribute(
                    "errorMessage",
                    pendingMessage()
                );
            } else {
                cart.getQuantities().remove(productId);

                redirect.addFlashAttribute(
                    "successMessage",
                    "Produk dihapus dari keranjang."
                );
            }
        }

        return "redirect:/cart";
    }

    private String change(
            Long productId,
            Integer quantity,
            boolean add,
            HttpSession session,
            RedirectAttributes redirect) {

        synchronized (session) {
            CartSession cart = CartSession.get(session);
            String error = null;

            if (cart.getPending() != null) {
                error = pendingMessage();

            } else if (productId == null
                    || productId <= 0
                    || quantity == null
                    || quantity < 1
                    || quantity > 999) {

                error = "Pilih produk dan jumlah 1–999.";

            } else if (!add
                    && !cart.getQuantities().containsKey(productId)) {

                error = "Produk belum ada di keranjang.";

            } else if (add
                    && !cart.getQuantities().containsKey(productId)
                    && cart.getQuantities().size() >= 10) {

                error = "Maksimal 10 jenis produk per pesanan.";

            } else {
                try {
                    ProductResponse product =
                        productProcess.getProductById(productId);

                    long nextQuantity = add
                        ? (long) cart.getQuantities()
                            .getOrDefault(productId, 0) + quantity
                        : quantity;

                    if (!productId.equals(product.getId())
                            || !Boolean.TRUE.equals(product.getActive())
                            || product.getPrice().signum() <= 0) {

                        error = "Produk ini belum dapat dibeli.";

                    } else if (nextQuantity > 999
                            || nextQuantity > product.getStock()) {

                        error = "Jumlah melebihi stok yang tersedia: "
                            + product.getStock() + ".";

                    } else {
                        cart.getQuantities().put(
                            productId,
                            (int) nextQuantity
                        );

                        redirect.addFlashAttribute(
                            "successMessage",
                            "Keranjang berhasil diperbarui."
                        );
                    }

                } catch (RestClientException exception) {
                    error = "Produk belum dapat diperiksa. "
                        + "Keranjang tidak diubah.";
                }
            }

            if (error != null) {
                redirect.addFlashAttribute("errorMessage", error);
            }
        }

        return "redirect:/cart";
    }

    private String pendingMessage() {
        return "Periksa hasil checkout terlebih dahulu "
            + "sebelum mengubah keranjang.";
    }
}