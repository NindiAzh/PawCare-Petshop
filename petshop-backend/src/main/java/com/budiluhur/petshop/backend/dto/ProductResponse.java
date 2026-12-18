package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.budiluhur.petshop.backend.entity.Product;
import com.budiluhur.petshop.backend.model.PetType;
import com.budiluhur.petshop.backend.model.ProductCategory;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        ProductCategory category,
        PetType petType,
        BigDecimal price,
        Integer stock,
        String description,
        String imagePath,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getCategory(),
                product.getPetType(),
                product.getPrice(),
                product.getStock(),
                product.getDescription(),
                product.getImagePath(),
                product.getActive(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}