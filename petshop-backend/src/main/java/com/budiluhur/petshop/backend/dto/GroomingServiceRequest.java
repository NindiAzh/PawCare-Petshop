package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;

import com.budiluhur.petshop.backend.model.PetType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GroomingServiceRequest(

        @NotBlank(message = "Kode layanan wajib diisi.")
        @Size(
                max = 50,
                message = "Kode layanan maksimal 50 karakter."
        )
        String serviceCode,

        @NotBlank(message = "Nama layanan wajib diisi.")
        @Size(
                max = 150,
                message = "Nama layanan maksimal 150 karakter."
        )
        String name,

        @NotNull(message = "Jenis hewan wajib diisi.")
        PetType petType,

        @NotNull(message = "Harga layanan wajib diisi.")
        @DecimalMin(
                value = "0.01",
                message = "Harga layanan minimal 0.01."
        )
        @Digits(
                integer = 13,
                fraction = 2,
                message = "Harga maksimal 13 digit bilangan bulat "
                        + "dan 2 angka desimal."
        )
        BigDecimal price,

        @Size(
                max = 1000,
                message = "Deskripsi maksimal 1000 karakter."
        )
        String description,

        @NotNull(message = "Status aktif wajib diisi.")
        Boolean active

) {
}