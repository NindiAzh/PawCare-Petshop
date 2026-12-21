package com.budiluhur.petshop.frontend.controller;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.budiluhur.petshop.frontend.process.PaymentProcess;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AdminScheduleController {
    private final PaymentProcess payments;
    public AdminScheduleController(PaymentProcess payments) { this.payments = payments; }

    @GetMapping("/admin/grooming-schedule")
    public String schedule(@RequestParam(name="date", required=false)
            @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date,
            Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Jakarta"));
        LocalDate selected = date == null ? today : date;
        model.addAttribute("selectedDate", selected);
        model.addAttribute("todayDate", today);
        model.addAttribute("slots", List.of());
        try { model.addAttribute("slots", payments.schedule(selected)); }
        catch (RestClientException ex) {
            response.setStatus(502);
            model.addAttribute("errorMessage", "Jadwal belum dapat dimuat. Periksa koneksi backend lalu perbarui halaman.");
        }
        return "admin/schedule";
    }

    @PostMapping("/admin/grooming-schedule")
    public String update(@RequestParam("date") @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam("slotCode") String slotCode, @RequestParam("closed") boolean closed,
            RedirectAttributes redirect) {
        try {
            payments.setClosed(date, slotCode, closed);
            redirect.addFlashAttribute("successMessage", closed ? "Slot berhasil ditutup." : "Slot berhasil dibuka.");
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Jadwal tidak dapat diubah. Slot yang terisi atau sedang menunggu pembayaran tidak dapat ditutup. Perbarui jadwal terlebih dahulu.");
        }
        redirect.addAttribute("date", date.toString());
        return "redirect:/admin/grooming-schedule";
    }
}