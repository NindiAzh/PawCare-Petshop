package com.budiluhur.petshop.frontend.controller;

import java.security.Principal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.IntStream;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;

import com.budiluhur.petshop.frontend.model.MonthlyPaymentSummaryResponse;
import com.budiluhur.petshop.frontend.process.PaymentProcess;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AdminAccessController {

    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

    private static final List<String> MONTH_NAMES = List.of(
            "Januari",
            "Februari",
            "Maret",
            "April",
            "Mei",
            "Juni",
            "Juli",
            "Agustus",
            "September",
            "Oktober",
            "November",
            "Desember");

    private final PaymentProcess payments;

    public AdminAccessController(PaymentProcess payments) {
        this.payments = payments;
    }

    @GetMapping("/admin/login")
    public String login(
            @RequestParam(name = "error", required = false) String error,
            @RequestParam(name = "logout", required = false) String logout,
            HttpServletRequest request,
            Model model) {

        if (request.isUserInRole("ADMIN")) {
            return "redirect:/admin";
        }

        model.addAttribute("loginError", error != null);
        model.addAttribute("loggedOut", logout != null);

        return "admin/login";
    }

    @GetMapping({"/admin", "/admin/"})
    public String dashboard(
            @RequestParam(name = "year", required = false) String year,
            @RequestParam(name = "month", required = false) String month,
            Principal principal,
            Model model) {

        YearMonth current = YearMonth.now(WIB);
        YearMonth selected = current;
        boolean valid = true;

        try {
            int selectedYear = year == null || year.isBlank()
                    ? current.getYear()
                    : Integer.parseInt(year.trim());

            int selectedMonth = month == null || month.isBlank()
                    ? current.getMonthValue()
                    : Integer.parseInt(month.trim());

            if (selectedYear < 1000
                    || selectedYear > 9998
                    || selectedMonth < 1
                    || selectedMonth > 12) {

                throw new IllegalArgumentException(
                        "Periode tidak valid.");
            }

            selected = YearMonth.of(selectedYear, selectedMonth);

        } catch (IllegalArgumentException ex) {
            valid = false;

            model.addAttribute(
                    "summaryError",
                    "Bulan atau tahun tidak valid. "
                    + "Silakan pilih periode yang tersedia.");
        }

        MonthlyPaymentSummaryResponse summary = null;

        if (valid) {
            try {
                summary = payments.monthlySummary(
                        selected.getYear(),
                        selected.getMonthValue());

            } catch (RestClientException ex) {
                model.addAttribute(
                        "summaryError",
                        "Pemasukan belum dapat dimuat. "
                        + "Periksa backend, lalu klik Tampilkan lagi.");
            }
        }

        model.addAttribute("adminName", principal.getName());
        model.addAttribute("summary", summary);
        model.addAttribute("selectedYear", selected.getYear());
        model.addAttribute("selectedMonth", selected.getMonthValue());

        model.addAttribute(
                "periodLabel",
                MONTH_NAMES.get(selected.getMonthValue() - 1)
                + " "
                + selected.getYear());

        model.addAttribute(
                "months",
                IntStream.rangeClosed(1, 12)
                        .mapToObj(number -> new MonthOption(
                                number,
                                MONTH_NAMES.get(number - 1)))
                        .toList());

        model.addAttribute(
                "years",
                yearOptions(current, selected, summary));

        return "admin/dashboard";
    }

    private List<Integer> yearOptions(
            YearMonth current,
            YearMonth selected,
            MonthlyPaymentSummaryResponse summary) {

        int currentYear = current.getYear();

        // Rentang awal: 5 tahun sebelum sampai 5 tahun sesudah tahun berjalan.
        int startYear = Math.max(1000, currentYear - 5);
        int endYear = Math.min(9998, currentYear + 5);

        // Sertakan tahun pembayaran pertama agar riwayat lama tetap tersedia.
        if (summary != null) {
            int firstPaymentYear = Math.max(
                    1000,
                    Math.min(9998, summary.firstPaymentYear())
            );

            startYear = Math.min(startYear, firstPaymentYear);
            endYear = Math.max(endYear, firstPaymentYear);
        }

        // Pertahankan tahun yang sedang dipilih.
        startYear = Math.min(startYear, selected.getYear());
        endYear = Math.max(endYear, selected.getYear());

        // Urutkan tahun dari yang paling besar ke yang paling kecil.
        TreeSet<Integer> years =
                new TreeSet<>(Comparator.reverseOrder());

        for (int year = startYear; year <= endYear; year++) {
            years.add(year);
        }

        return List.copyOf(years);
    }

    public record MonthOption(int value, String label) {

        public int getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }
    }

    @GetMapping("/admin/dashboard")
    public String dashboardAlias() {
        return "redirect:/admin";
    }

    // AccessDeniedHandler juga dapat meneruskan request POST.
    @RequestMapping("/access-denied")
    public String accessDenied(HttpServletResponse response) {

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);

        return "error/access-denied";
    }
}