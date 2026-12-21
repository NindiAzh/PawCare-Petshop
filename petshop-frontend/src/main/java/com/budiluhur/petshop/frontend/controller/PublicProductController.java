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

import com.budiluhur.petshop.frontend.model.ProductResponse;
import com.budiluhur.petshop.frontend.process.ProductProcess;

@Controller
@RequestMapping("/products")
public class PublicProductController {

    private static final Logger LOG =
            LoggerFactory.getLogger(PublicProductController.class);

    private static final Set<String> CATEGORIES =
            Set.of("FOOD", "SNACK", "CARE", "ACCESSORY");

    private static final Set<String> PET_TYPES = Set.of("CAT", "DOG");

    private final ProductProcess productProcess;

    public PublicProductController(ProductProcess productProcess) {
        this.productProcess = productProcess;
    }

    @GetMapping
    public String showCatalog(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "category", defaultValue = "") String category,
            @RequestParam(name = "petType", defaultValue = "") String petType,
            Model model,
            HttpServletResponse response) {

        String query = q.trim();
        String selectedCategory = category.trim().toUpperCase(Locale.ROOT);
        String selectedPetType = petType.trim().toUpperCase(Locale.ROOT);

        model.addAttribute("query", query);
        model.addAttribute("selectedCategory", selectedCategory);
        model.addAttribute("selectedPetType", selectedPetType);
        model.addAttribute("hasFilters", !query.isEmpty()
                || !selectedCategory.isEmpty() || !selectedPetType.isEmpty());
        model.addAttribute("products", List.of());
        model.addAttribute("totalActiveProducts", 0);
        model.addAttribute("invalidFilter", false);
        model.addAttribute("errorMessage", null);

        boolean invalidFilter = query.length() > 100
                || (!selectedCategory.isEmpty()
                    && !CATEGORIES.contains(selectedCategory))
                || (!selectedPetType.isEmpty()
                    && !PET_TYPES.contains(selectedPetType));

        if (invalidFilter) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("invalidFilter", true);
            model.addAttribute("errorMessage",
                    "Gunakan kata pencarian maksimal 100 karakter dan "
                    + "pilih kategori serta jenis hewan dari pilihan yang tersedia.");
            return "public/products";
        }

        try {
            List<ProductResponse> activeProducts = productProcess.getAllProducts()
                    .stream()
                    .filter(product -> Boolean.TRUE.equals(product.getActive()))
                    .toList();

            for (ProductResponse product : activeProducts) {
                if (product.getId() <= 0
                        || product.getPrice().signum() < 0
                        || product.getStock() < 0) {
                    throw new RestClientException(
                            "Nilai produk dari backend tidak sesuai.");
                }
            }

            String keyword = query.toLowerCase(Locale.ROOT);

            List<ProductResponse> products = activeProducts.stream()
                    .filter(product -> keyword.isEmpty()
                            || product.getName().toLowerCase(Locale.ROOT)
                                    .contains(keyword)
                            || product.getSku().toLowerCase(Locale.ROOT)
                                    .contains(keyword))
                    .filter(product -> selectedCategory.isEmpty()
                            || selectedCategory.equals(product.getCategory()))
                    .filter(product -> selectedPetType.isEmpty()
                            || selectedPetType.equals(product.getPetType())
                            || "BOTH".equals(product.getPetType()))
                    .toList();

            model.addAttribute("products", products);
            model.addAttribute("totalActiveProducts", activeProducts.size());
        } catch (RestClientException ex) {
            LOG.warn("Gagal memuat katalog produk dari backend: {}",
                    ex.getClass().getSimpleName());
            response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
            model.addAttribute("errorMessage",
                    "Katalog produk belum dapat dimuat. Silakan coba lagi.");
        }

        return "public/products";
    }
}