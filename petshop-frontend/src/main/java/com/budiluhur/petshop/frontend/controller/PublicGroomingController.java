package com.budiluhur.petshop.frontend.controller;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;

import com.budiluhur.petshop.frontend.model.GroomingServiceResponse;
import com.budiluhur.petshop.frontend.process.GroomingServiceProcess;

@Controller
@RequestMapping("/grooming")
public class PublicGroomingController {

    private static final Logger LOG =
            LoggerFactory.getLogger(PublicGroomingController.class);

    private static final Set<String> PET_TYPES = Set.of("CAT", "DOG");

    private final GroomingServiceProcess groomingServiceProcess;

    public PublicGroomingController(
            GroomingServiceProcess groomingServiceProcess) {
        this.groomingServiceProcess = groomingServiceProcess;
    }

    @GetMapping
    public String showGrooming(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "petType", defaultValue = "") String petType,
            Model model,
            HttpServletResponse response) {

        String query = q.trim();
        String selectedPetType = petType.trim().toUpperCase(Locale.ROOT);

        model.addAttribute("query", query);
        model.addAttribute("selectedPetType", selectedPetType);
        model.addAttribute("services", List.of());
        model.addAttribute("totalActiveServices", 0);
        model.addAttribute("hasFilters",
                !query.isEmpty() || !selectedPetType.isEmpty());
        model.addAttribute("invalidFilter", false);
        model.addAttribute("errorMessage", null);

        boolean invalidFilter = query.length() > 100
                || (!selectedPetType.isEmpty()
                    && !PET_TYPES.contains(selectedPetType));

        if (invalidFilter) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("invalidFilter", true);
            model.addAttribute("errorMessage",
                    "Gunakan kata pencarian maksimal 100 karakter dan "
                    + "pilih jenis hewan dari pilihan yang tersedia.");
            return "public/grooming";
        }

        try {
            List<GroomingServiceResponse> activeServices =
                    groomingServiceProcess.getAllServices().stream()
                            .filter(service -> Boolean.TRUE.equals(
                                    service.getActive()))
                            .toList();

            String keyword = query.toLowerCase(Locale.ROOT);

            List<GroomingServiceResponse> services = activeServices.stream()
                    .filter(service -> keyword.isEmpty()
                            || service.getName().toLowerCase(Locale.ROOT)
                                    .contains(keyword)
                            || service.getServiceCode().toLowerCase(Locale.ROOT)
                                    .contains(keyword))
                    .filter(service -> selectedPetType.isEmpty()
                            || selectedPetType.equals(service.getPetType())
                            || "BOTH".equals(service.getPetType()))
                    .toList();

            model.addAttribute("services", services);
            model.addAttribute("totalActiveServices", activeServices.size());
        } catch (RestClientException ex) {
            LOG.warn("Gagal memuat layanan grooming dari backend: {}",
                    ex.getClass().getSimpleName());
            response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
            model.addAttribute("errorMessage",
                    "Daftar layanan grooming belum dapat dimuat. "
                    + "Silakan coba lagi.");
        }

        return "public/grooming";
    }
}