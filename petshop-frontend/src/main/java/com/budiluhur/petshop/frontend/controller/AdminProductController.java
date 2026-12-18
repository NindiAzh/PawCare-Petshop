package com.budiluhur.petshop.frontend.controller;

import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;

import com.budiluhur.petshop.frontend.model.ProductResponse;
import com.budiluhur.petshop.frontend.process.ProductProcess;

import jakarta.servlet.http.HttpServletResponse;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    private static final Logger log =
            LoggerFactory.getLogger(AdminProductController.class);

    private final ProductProcess productProcess;

    public AdminProductController(ProductProcess productProcess) {
        this.productProcess = productProcess;
    }

    @GetMapping
    public String showProducts(
            @RequestParam(name = "q", defaultValue = "") String q,
            Model model,
            HttpServletResponse response) {

        String query = q.trim();
        String keyword = query.toLowerCase(Locale.ROOT);

        model.addAttribute("query", query);
        model.addAttribute("products", List.of());
        model.addAttribute("totalProducts", 0);
        model.addAttribute("errorMessage", null);

        try {
            List<ProductResponse> allProducts =
                    productProcess.getAllProducts();

            List<ProductResponse> products = allProducts.stream()
                    .filter(product ->
                            keyword.isEmpty()
                            || product.getName()
                                    .toLowerCase(Locale.ROOT)
                                    .contains(keyword)
                            || product.getSku()
                                    .toLowerCase(Locale.ROOT)
                                    .contains(keyword))
                    .toList();

            model.addAttribute("products", products);
            model.addAttribute("totalProducts", allProducts.size());

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil daftar produk dari API.", ex);
            response.setStatus(HttpStatus.BAD_GATEWAY.value());

            model.addAttribute(
                    "errorMessage",
                    "Daftar produk belum dapat dimuat. "
                    + "Silakan coba lagi."
            );
        }

        return "admin/products/list";
    }
}