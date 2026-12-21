package com.budiluhur.petshop.frontend.controller;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.budiluhur.petshop.frontend.model.AdminOrderForm;
import com.budiluhur.petshop.frontend.model.CustomerResponse;
import com.budiluhur.petshop.frontend.model.ProductResponse;
import com.budiluhur.petshop.frontend.model.SalesOrderResponse;
import com.budiluhur.petshop.frontend.process.CustomerProcess;
import com.budiluhur.petshop.frontend.process.ProductProcess;
import com.budiluhur.petshop.frontend.process.SalesOrderProcess;
import com.budiluhur.petshop.frontend.process.PaymentProcess;
import com.budiluhur.petshop.frontend.model.PaymentResponse;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {
    private static final String LIST = "admin/orders/list";
    private static final String FORM = "admin/orders/form";
    private static final String DETAIL = "admin/orders/detail";
    private final SalesOrderProcess orderProcess;
    private final ProductProcess productProcess;
    private final CustomerProcess customerProcess;
    private final PaymentProcess payments;
    private static final String POS_TOKEN = "pawcare.pos.token";
    private static final String POS_DONE = "pawcare.pos.completed";
    private static final SecureRandom RANDOM = new SecureRandom();

    public AdminOrderController(SalesOrderProcess orderProcess,
            ProductProcess productProcess, CustomerProcess customerProcess, PaymentProcess payments) {
        this.orderProcess = orderProcess;
        this.productProcess = productProcess;
        this.customerProcess = customerProcess;
        this.payments = payments;
    }
    @InitBinder("orderForm")
    public void bind(WebDataBinder binder) {
        binder.setAllowedFields("customerId", "fulfillmentType", "deliveryAddress", "notes",
                "items[*].productId", "items[*].quantity", "paymentMethod", "cashReceived");
        binder.setAutoGrowCollectionLimit(10);
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @ModelAttribute
    public void pageDefaults(Model model, HttpSession session, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        synchronized (session) {
            if (session.getAttribute(POS_TOKEN) == null) {
                byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
                session.setAttribute(POS_TOKEN, HexFormat.of().formatHex(bytes));
            }
            model.addAttribute("posToken", session.getAttribute(POS_TOKEN));
        }
        model.addAttribute("payment", null);
    }
    @GetMapping
    public String list(@RequestParam(name = "tab", defaultValue = "paid") String tab,
            Model model, HttpServletResponse response) {
        String selected = Set.of("paid", "unpaid", "all").contains(tab) ? tab : "paid";
        model.addAttribute("selectedTab", selected);
        model.addAttribute("orders", List.of());
        model.addAttribute("loadFailed", false);
        try {
            List<SalesOrderResponse> all = orderProcess.getAllOrders();
            model.addAttribute("orders", all.stream().filter(o -> "all".equals(selected)
                    || ("paid".equals(selected) == "PAID".equals(o.paymentStatus()))).toList());
        } catch (RestClientException ex) {
            response.setStatus(OrderUiErrors.readStatus(ex));
            model.addAttribute("loadFailed", true);
            model.addAttribute("errorMessage", OrderUiErrors.message(ex));
        }
        return LIST;
    }
    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Model model, HttpServletResponse response) {
        if (!model.containsAttribute("reviewFulfillmentType")) model.addAttribute("reviewFulfillmentType", "");
        if (!model.containsAttribute("reviewDeliveryAddress")) model.addAttribute("reviewDeliveryAddress", "");
        if (!model.containsAttribute("reviewVerificationNote")) model.addAttribute("reviewVerificationNote", "");
        try {
            try { model.addAttribute("payment", payments.getAdmin("ORDER", id)); }
            catch (RestClientResponseException ex) { if (ex.getStatusCode().value() != 404) throw ex; }
            model.addAttribute("order", orderProcess.getOrder(id));
        }
        catch (RestClientException ex) { return readError(ex, model, response); }
        return DETAIL;
    }
    @GetMapping("/add")
    public String addForm(Model model, HttpServletResponse response) {
        AdminOrderForm form = new AdminOrderForm();
        prepareForm(form, null, model);
        loadChoices(null, model, response);
        return FORM;
    }
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable("id") Long id, Model model, HttpServletResponse response) {
        try {
            SalesOrderResponse order = orderProcess.getOrder(id);
            if (!order.isCanEdit() || order.items().size() > 10) return cannotEdit(order, model, response);
            AdminOrderForm form = toForm(order);
            prepareForm(form, id, model);
            loadChoices(order, model, response);
            return FORM;
        } catch (RestClientException ex) { return readError(ex, model, response); }
    }
    @PostMapping("/add")
    public String add(@Valid @ModelAttribute("orderForm") AdminOrderForm form, BindingResult errors,
            @RequestParam(name = "posToken", defaultValue = "") String token,
            Model model, HttpSession session, HttpServletResponse response, RedirectAttributes redirect) {
        synchronized (session) {
            if (session.getAttribute(POS_DONE) instanceof Map<?, ?> completed && completed.get(token) instanceof String location)
                return location;
            if (!token.equals(session.getAttribute(POS_TOKEN))) errors.reject("session", "Formulir tidak berlaku. Muat ulang formulir transaksi toko.");
            if (!"DRAFT".equals(form.getPaymentMethod())) {
                form.setFulfillmentType("PICKUP");
                form.setDeliveryAddress(null);
            }
            if ("CASH".equals(form.getPaymentMethod()) && (form.getCashReceived() == null || form.getCashReceived().signum() <= 0))
                errors.rejectValue("cashReceived", "required", "Isi jumlah uang tunai yang diterima.");
            String result = save(null, null, form, errors, model, response, redirect, token);
            if (result.startsWith("redirect:/admin/orders/")) {
                Map<String, String> done = new LinkedHashMap<>();
                if (session.getAttribute(POS_DONE) instanceof Map<?, ?> previous)
                    previous.forEach((k, v) -> { if (k instanceof String a && v instanceof String b) done.put(a, b); });
                done.put(token, result);
                while (done.size() > 20) done.remove(done.keySet().iterator().next());
                session.setAttribute(POS_DONE, done);
                session.removeAttribute(POS_TOKEN);
            }
            return result;
        }
    }
    @PostMapping("/edit/{id}")
    public String edit(@PathVariable("id") Long id,
            @Valid @ModelAttribute("orderForm") AdminOrderForm form, BindingResult errors,
            Model model, HttpServletResponse response, RedirectAttributes redirect) {
        try {
            SalesOrderResponse original = orderProcess.getOrder(id);
            if (!original.isCanEdit() || original.items().size() > 10) return cannotEdit(original, model, response);
            return save(id, original, form, errors, model, response, redirect, null);
        } catch (RestClientException ex) { return readError(ex, model, response); }
    }
    @PostMapping("/{id}/status")
    public String changeStatus(@PathVariable("id") Long id, @RequestParam("status") String status,
            RedirectAttributes redirect) {
        if (!Set.of("READY", "SHIPPED", "COMPLETED", "CANCELLED").contains(status)) {
            redirect.addFlashAttribute("errorMessage", "Status tujuan tidak valid.");
        } else {
            try {
                orderProcess.updateStatus(id, status);
                redirect.addFlashAttribute("successMessage", "Status pesanan berhasil diperbarui.");
            } catch (RestClientException ex) { redirect.addFlashAttribute("errorMessage", OrderUiErrors.message(ex)); }
        }
        return "redirect:/admin/orders/" + id;
    }
    @GetMapping("/{id}/payment-status")
    @ResponseBody
    public ResponseEntity<?> paymentStatus(@PathVariable("id") Long id) {
        try { return ResponseEntity.ok(payments.getAdmin("ORDER", id)); }
        catch (RestClientException ex) { return ResponseEntity.status(OrderUiErrors.readStatus(ex)).body(Map.of("message", OrderUiErrors.message(ex))); }
    }
    @PostMapping("/{id}/pay-qr")
    public String payQr(@PathVariable("id") Long id, @RequestParam("paymentNumber") String number, RedirectAttributes redirect) {
        try {
            PaymentResponse value = payments.payAdmin("ORDER", id, number);
            redirect.addFlashAttribute("PAID".equals(value.status()) ? "successMessage" : "errorMessage",
                    "PAID".equals(value.status()) ? "Pembayaran tercatat pada riwayat pembayaran." : "Pembayaran sudah tidak berlaku.");
        } catch (RestClientException ex) { redirect.addFlashAttribute("errorMessage", OrderUiErrors.message(ex)); }
        return "redirect:/admin/orders/" + id;
    }
    @PostMapping("/{id}/payment")
    public String review(@PathVariable("id") Long id, @RequestParam("approved") boolean approved,
            @RequestParam(name = "verificationNote", defaultValue = "") String note,
            @RequestParam(name = "fulfillmentType", defaultValue = "") String fulfillmentType,
            @RequestParam(name = "deliveryAddress", defaultValue = "") String deliveryAddress,
            RedirectAttributes redirect) {
        String clean = note.trim();
        String type = fulfillmentType.trim();
        String address = deliveryAddress.trim();
        if (clean.length() < 3 || clean.length() > 500) {
            redirect.addFlashAttribute("errorMessage", "Catatan verifikasi wajib 3–500 karakter.");
            retainReview(redirect, clean, type, address);
        } else {
            try {
                SalesOrderResponse original = orderProcess.getOrder(id);
                String repairType = null;
                String repairAddress = null;
                if (approved && original.isNeedsFulfillment()) {
                    String error = null;
                    if (!Set.of("PICKUP", "DELIVERY").contains(type)) {
                        error = "Pilih ambil di toko atau diantar untuk pesanan lama ini.";
                    } else if ("SHIPPED".equals(original.status()) && !"DELIVERY".equals(type)) {
                        error = "Pesanan yang sedang dikirim harus memakai cara penerimaan diantar.";
                    } else if ("DELIVERY".equals(type) && (address.length() < 10 || address.length() > 500)) {
                        error = "Alamat pengantaran wajib 10–500 karakter.";
                    }
                    if (error != null) {
                        redirect.addFlashAttribute("errorMessage", error);
                        retainReview(redirect, clean, type, address);
                        return "redirect:/admin/orders/" + id;
                    }
                    repairType = type;
                    repairAddress = "DELIVERY".equals(type) ? address : null;
                }
                orderProcess.reviewPayment(id, approved, clean, repairType, repairAddress);
                redirect.addFlashAttribute("successMessage", approved
                        ? "PAID".equals(original.paymentStatus()) && original.isNeedsFulfillment()
                            ? "Cara penerimaan tersimpan. Nilai transaksi dan waktu pembayaran tetap."
                            : "Pembayaran telah diverifikasi admin."
                        : "Pembayaran ditolak. Pelanggan dapat mengirim konfirmasi ulang.");
            } catch (RestClientException ex) {
                redirect.addFlashAttribute("errorMessage", OrderUiErrors.message(ex));
                retainReview(redirect, clean, type, address);
            }
        }
        return "redirect:/admin/orders/" + id;
    }
    private void retainReview(RedirectAttributes redirect, String note, String type, String address) {
        redirect.addFlashAttribute("reviewVerificationNote", note);
        redirect.addFlashAttribute("reviewFulfillmentType", type);
        redirect.addFlashAttribute("reviewDeliveryAddress", address);
    }
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirect) {
        try {
            orderProcess.deleteOrder(id);
            redirect.addFlashAttribute("successMessage", "Pesanan berhasil dihapus dari daftar.");
        } catch (RestClientException ex) { redirect.addFlashAttribute("errorMessage", OrderUiErrors.message(ex)); }
        return "redirect:/admin/orders";
    }

    private String save(Long id, SalesOrderResponse original, AdminOrderForm form, BindingResult errors,
            Model model, HttpServletResponse response, RedirectAttributes redirect, String token) {
        prepareForm(form, id, model);
        Choices choices = loadChoices(original, model, response);
        if (choices == null) {
            model.addAttribute("fieldErrors", OrderUiErrors.fields(errors));
            return FORM;
        }
        // POS uses server validation so replay of a committed request still works
        // even if available stock has changed after the first submission.
        if (id != null || "DRAFT".equals(form.getPaymentMethod())) validateChoices(form, original, choices, errors);
        else validatePosItems(form, errors);
        if (errors.hasErrors()) {
            response.setStatus(400);
            model.addAttribute("fieldErrors", OrderUiErrors.fields(errors));
            return FORM;
        }
        try {
            SalesOrderResponse saved = id == null
                    ? "DRAFT".equals(form.getPaymentMethod()) ? orderProcess.addOrder(form) : orderProcess.addPos(form, token)
                    : orderProcess.updateOrder(id, form);
            if ("EXPIRED".equals(saved.paymentStatus())) redirect.addFlashAttribute("errorMessage", "Waktu pembayaran habis. Pesanan dibatalkan dan stok dikembalikan.");
            else redirect.addFlashAttribute("successMessage", id == null ? "Transaksi toko tercatat. Periksa ringkasan pembayaran." : "Pesanan berhasil diperbarui.");
            return "redirect:/admin/orders/" + saved.id();
        } catch (RestClientException ex) {
            errors.reject("order.save", OrderUiErrors.message(ex));
            model.addAttribute("saveUncertain", !OrderUiErrors.rejected(ex));
            response.setStatus(OrderUiErrors.rejected(ex) ? 400 : 502);
            model.addAttribute("fieldErrors", OrderUiErrors.fields(errors));
            return FORM;
        }
    }
    private void validatePosItems(AdminOrderForm form, BindingResult errors) {
        Set<Long> selected = new HashSet<>();
        for (int i = 0; i < form.getItems().size(); i++) {
            AdminOrderForm.Item item = form.getItems().get(i);
            if (item == null) { errors.reject("items", "Baris produk tidak valid."); continue; }
            if (item.getProductId() == null) {
                if (item.getQuantity() != null && item.getQuantity() != 1)
                    errors.rejectValue("items[" + i + "].productId", "required", "Pilih produk pada baris ini.");
                continue;
            }
            if (!selected.add(item.getProductId())) errors.rejectValue("items[" + i + "].productId", "duplicate", "Gabungkan jumlah produk yang sama dalam satu baris.");
            if (item.getQuantity() == null) errors.rejectValue("items[" + i + "].quantity", "required", "Jumlah wajib diisi.");
        }
        if (selected.isEmpty()) errors.reject("items", "Pilih minimal satu produk.");
    }
    private Choices loadChoices(SalesOrderResponse original, Model model, HttpServletResponse response) {
        model.addAttribute("customers", List.of());
        model.addAttribute("products", List.of());
        model.addAttribute("optionsAvailable", false);
        model.addAttribute("deliveryFee", java.math.BigDecimal.ZERO);
        try {
            List<CustomerResponse> customers = customerProcess.getAllCustomers().stream()
                    .filter(c -> Boolean.TRUE.equals(c.getActive()) || (original != null && c.getId().equals(original.customerId()))).toList();
            Set<Long> oldProductIds = original == null ? Set.of() : original.items().stream()
                    .map(SalesOrderResponse.Item::productId).collect(java.util.stream.Collectors.toSet());
            List<ProductResponse> products = productProcess.getAllProducts().stream()
                    .filter(p -> Boolean.TRUE.equals(p.getActive()) || oldProductIds.contains(p.getId())).toList();
            model.addAttribute("customers", customers);
            model.addAttribute("products", products);
            model.addAttribute("deliveryFee", orderProcess.getOptions().deliveryFee());
            model.addAttribute("optionsAvailable", !customers.isEmpty() && !products.isEmpty());
            return new Choices(customers, products);
        } catch (RestClientException ex) {
            response.setStatus(502);
            model.addAttribute("errorMessage", "Pilihan pelanggan, produk, atau ongkir belum dapat dimuat.");
            return null;
        }
    }
    private void validateChoices(AdminOrderForm form, SalesOrderResponse original, Choices choices, BindingResult errors) {
        if (!errors.hasFieldErrors("customerId") && choices.customers().stream().noneMatch(c -> c.getId().equals(form.getCustomerId()))) {
            errors.rejectValue("customerId", "customer", "Pilih pelanggan dari daftar.");
        }
        if ("DELIVERY".equals(form.getFulfillmentType()) && (form.getDeliveryAddress() == null || form.getDeliveryAddress().length() < 10)) {
            errors.rejectValue("deliveryAddress", "address", "Alamat pengantaran wajib diisi, minimal 10 karakter.");
        }
        Map<Long, Integer> old = new HashMap<>();
        if (original != null) original.items().forEach(i -> old.put(i.productId(), i.quantity()));
        Set<Long> selected = new HashSet<>();
        for (int index = 0; index < form.getItems().size(); index++) {
            AdminOrderForm.Item item = form.getItems().get(index);
            String prefix = "items[" + index + "]";
            if (item == null) { errors.reject("order.item", "Baris produk tidak valid."); continue; }
            if (item.getProductId() == null) {
                if (item.getQuantity() != null && item.getQuantity() != 1) errors.rejectValue(prefix + ".productId", "required", "Pilih produk pada baris ini.");
                continue;
            }
            if (!selected.add(item.getProductId())) errors.rejectValue(prefix + ".productId", "duplicate", "Produk sama cukup ditulis sekali; gabungkan jumlahnya.");
            ProductResponse product = choices.products().stream().filter(p -> p.getId().equals(item.getProductId())).findFirst().orElse(null);
            if (product == null) errors.rejectValue(prefix + ".productId", "product", "Pilih produk dari daftar.");
            if (item.getQuantity() == null) errors.rejectValue(prefix + ".quantity", "required", "Jumlah wajib diisi.");
            if (product != null && item.getQuantity() != null && item.getQuantity() > 0) {
                int oldQuantity = old.getOrDefault(item.getProductId(), 0);
                if (!Boolean.TRUE.equals(product.getActive()) && item.getQuantity() > oldQuantity) errors.rejectValue(prefix + ".quantity", "inactive", "Jumlah produk nonaktif tidak boleh ditambah.");
                if (item.getQuantity() > (long) product.getStock() + oldQuantity) errors.rejectValue(prefix + ".quantity", "stock", "Jumlah melebihi stok yang tersedia.");
            }
        }
        if (selected.isEmpty()) errors.reject("order.items", "Pilih minimal satu produk.");
    }
    private void prepareForm(AdminOrderForm form, Long id, Model model) {
        while (form.getItems().size() < 10) form.getItems().add(new AdminOrderForm.Item());
        model.addAttribute("orderForm", form);
        model.addAttribute("editMode", id != null);
        model.addAttribute("orderId", id);
        model.addAttribute("fieldErrors", Map.of());
        model.addAttribute("saveUncertain", false);
    }
    private AdminOrderForm toForm(SalesOrderResponse order) {
        AdminOrderForm form = new AdminOrderForm();
        form.setCustomerId(order.customerId());
        form.setFulfillmentType(order.fulfillmentType());
        form.setDeliveryAddress(order.deliveryAddress());
        form.setNotes(order.notes());
        order.items().forEach(i -> {
            AdminOrderForm.Item item = new AdminOrderForm.Item();
            item.setProductId(i.productId()); item.setQuantity(i.quantity()); form.getItems().add(item);
        });
        return form;
    }
    private String cannotEdit(SalesOrderResponse order, Model model, HttpServletResponse response) {
        model.addAttribute("order", order);
        model.addAttribute("errorMessage", order.items().size() > 10
                ? "Pesanan ini memiliki lebih dari 10 jenis produk; tidak dapat diedit melalui formulir ini."
                : "Pesanan hanya dapat diedit saat menunggu diproses dan belum dibayar.");
        response.setStatus(409);
        return DETAIL;
    }
    private String readError(RestClientException ex, Model model, HttpServletResponse response) {
        model.addAttribute("order", null);
        model.addAttribute("errorMessage", OrderUiErrors.message(ex));
        response.setStatus(OrderUiErrors.readStatus(ex));
        return DETAIL;
    }
    private record Choices(List<CustomerResponse> customers, List<ProductResponse> products) { }
}