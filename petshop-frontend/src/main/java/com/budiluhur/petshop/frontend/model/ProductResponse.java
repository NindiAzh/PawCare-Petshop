package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductResponse {

    private Long id;
    private String sku;
    private String name;
    private String category;
    private String petType;
    private BigDecimal price;
    private Integer stock;
    private String description;
    private String imagePath;
    private Boolean active;

    public ProductResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getPetType() {
        return petType;
    }

    public void setPetType(String petType) {
        this.petType = petType;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    @JsonIgnore
    public String getImageUrl() {
        return safeImageUrl(imagePath);
    }

    public static String safeImageUrl(String path) {
        if (path == null || path.contains("..")) {
            return null;
        }
        return path.matches(
                "/(?:uploads/products|images/products)/"
                + "(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_.-]+\\.(?:jpg|jpeg|png|webp|gif)")
                ? path : null;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public String getCategoryLabel() {
        if (category == null) {
            return "-";
        }

        return switch (category) {
            case "FOOD" -> "Makanan";
            case "SNACK" -> "Camilan";
            case "CARE" -> "Perawatan";
            case "ACCESSORY" -> "Aksesori";
            default -> category;
        };
    }

    public String getPetTypeLabel() {
        if (petType == null) {
            return "-";
        }

        return switch (petType) {
            case "CAT" -> "Kucing";
            case "DOG" -> "Anjing";
            case "BOTH" -> "Kucing & Anjing";
            default -> petType;
        };
    }
}

