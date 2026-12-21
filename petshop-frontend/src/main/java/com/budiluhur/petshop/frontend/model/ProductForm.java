package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ProductForm {

    @NotBlank(message = "SKU wajib diisi.")
    @Size(max = 50, message = "SKU maksimal 50 karakter.")
    private String sku;

    @NotBlank(message = "Nama produk wajib diisi.")
    @Size(max = 150, message = "Nama produk maksimal 150 karakter.")
    private String name;

    @NotBlank(message = "Kategori produk wajib dipilih.")
    @Pattern(
            regexp = "FOOD|SNACK|CARE|ACCESSORY",
            message = "Kategori produk tidak valid."
    )
    private String category;

    @NotBlank(message = "Jenis hewan wajib dipilih.")
    @Pattern(
            regexp = "CAT|DOG|BOTH",
            message = "Jenis hewan tidak valid."
    )
    private String petType;

    @NotNull(message = "Harga wajib diisi.")
    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Harga harus lebih besar dari 0."
    )
    @Digits(
            integer = 13,
            fraction = 2,
            message = "Harga maksimal 13 digit sebelum koma dan 2 digit desimal."
    )
    private BigDecimal price;

    @NotNull(message = "Stok wajib diisi.")
    @Min(value = 0, message = "Stok tidak boleh negatif.")
    private Integer stock = 0;

    @Size(max = 1000, message = "Deskripsi maksimal 1000 karakter.")
    private String description;

    @Size(max = 255, message = "Alamat gambar maksimal 255 karakter.")
    private String imagePath;

    private MultipartFile imageFile;

    @NotNull(message = "Status aktif wajib diisi.")
    private Boolean active = Boolean.TRUE;

    public ProductForm() {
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
    public MultipartFile getImageFile() {
        return imageFile;
    }

    public void setImageFile(MultipartFile imageFile) {
        this.imageFile = imageFile;
    }

    @JsonIgnore
    public String getImagePreviewUrl() {
        return ProductResponse.safeImageUrl(imagePath);
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
