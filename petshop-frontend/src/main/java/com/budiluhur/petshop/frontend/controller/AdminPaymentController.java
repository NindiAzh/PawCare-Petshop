package com.budiluhur.petshop.frontend.controller;

import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.client.RestClientException;
import com.budiluhur.petshop.frontend.process.PaymentProcess;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AdminPaymentController {
    private final PaymentProcess payments;
    public AdminPaymentController(PaymentProcess payments) { this.payments = payments; }

    @GetMapping("/admin/payments")
    public String history(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("payments", List.of());
        model.addAttribute("loadFailed", false);
        try { model.addAttribute("payments", payments.history()); }
        catch (RestClientException ex) {
            response.setStatus(502);
            model.addAttribute("loadFailed", true);
            model.addAttribute("errorMessage", "Riwayat pembayaran belum dapat dimuat. Coba perbarui halaman.");
        }
        return "admin/payments/list";
    }
}