package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class GroomingServiceForm {

    @NotBlank(message = "Kode layanan wajib diisi.")
    @Size(max = 50, message = "Kode layanan maksimal 50 karakter.")
    private String serviceCode;

    @NotBlank(message = "Nama layanan wajib diisi.")
    @Size(max = 150, message = "Nama layanan maksimal 150 karakter.")
    private String name;

    @NotBlank(message = "Jenis hewan wajib dipilih.")
    @Pattern(regexp = "CAT|DOG|BOTH",
            message = "Pilih jenis hewan yang tersedia.")
    private String petType;

    @NotNull(message = "Harga layanan wajib diisi.")
    @DecimalMin(value = "0.01", message = "Harga layanan minimal 0.01.")
    @Digits(integer = 13, fraction = 2,
            message = "Harga maksimal 13 digit bilangan bulat dan 2 angka desimal.")
    private BigDecimal price;

    @Size(max = 1000, message = "Deskripsi maksimal 1000 karakter.")
    private String description;

    @NotNull(message = "Status aktif wajib diisi.")
    private Boolean active = Boolean.TRUE;

    public String getServiceCode() {
        return serviceCode;
    }

    public void setServiceCode(String serviceCode) {
        this.serviceCode = serviceCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}