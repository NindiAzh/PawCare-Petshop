package com.budiluhur.petshop.backend.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.dto.ProductRequest;
import com.budiluhur.petshop.backend.dto.ProductResponse;
import com.budiluhur.petshop.backend.service.ProductService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/product")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping("/add")
    public ApiResponse<ProductResponse> addProduct(
            @Valid @RequestBody ProductRequest request
    ) {
        ProductResponse product =
                productService.addProduct(request);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Produk berhasil ditambahkan."
                ),
                product
        );
    }

    @GetMapping("/getAll")
    public ApiResponse<List<ProductResponse>> getAllProducts() {
        List<ProductResponse> products =
                productService.getAllProducts();

        return new ApiResponse<>(
                new Status(200, "Success"),
                products
        );
    }

    @GetMapping("/getById/{id}")
    public ApiResponse<ProductResponse> getProductById(
            @PathVariable("id") Long id
    ) {
        ProductResponse product =
                productService.getProductById(id);

        return new ApiResponse<>(
                new Status(200, "Success"),
                product
        );
    }

    @PutMapping("/update/{id}")
    public ApiResponse<ProductResponse> updateProduct(
            @PathVariable("id") Long id,
            @Valid @RequestBody ProductRequest request
    ) {
        ProductResponse product =
                productService.updateProduct(id, request);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Produk berhasil diperbarui."
                ),
                product
        );
    }

    @DeleteMapping("/deleteById/{id}")
    public ApiResponse<Void> deleteProduct(
            @PathVariable("id") Long id
    ) {
        productService.deleteProduct(id);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Produk berhasil dihapus."
                ),
                null
        );
    }
}