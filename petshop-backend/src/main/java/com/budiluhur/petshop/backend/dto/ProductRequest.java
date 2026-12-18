package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;

import com.budiluhur.petshop.backend.model.PetType;
import com.budiluhur.petshop.backend.model.ProductCategory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductRequest(

        @NotBlank(message = "SKU wajib diisi.")
        @Size(
                max = 50,
                message = "SKU maksimal 50 karakter."
        )
        String sku,

        @NotBlank(message = "Nama produk wajib diisi.")
        @Size(
                max = 150,
                message = "Nama produk maksimal 150 karakter."
        )
        String name,

        @NotNull(message = "Kategori produk wajib diisi.")
        ProductCategory category,

        @NotNull(message = "Jenis hewan wajib diisi.")
        PetType petType,

        @NotNull(message = "Harga wajib diisi.")
        @DecimalMin(
                value = "0.01",
                message = "Harga minimal 0.01."
        )
        @Digits(
                integer = 13,
                fraction = 2,
                message = "Harga maksimal 13 digit bilangan bulat "
                        + "dan 2 angka desimal."
        )
        BigDecimal price,

        @NotNull(message = "Stok wajib diisi.")
        @Min(
                value = 0,
                message = "Stok tidak boleh negatif."
        )
        Integer stock,

        @Size(
                max = 1000,
                message = "Deskripsi maksimal 1000 karakter."
        )
        String description,

        @Size(
                max = 255,
                message = "Lokasi gambar maksimal 255 karakter."
        )
        String imagePath,

        @NotNull(message = "Status aktif wajib diisi.")
        Boolean active

) {
}