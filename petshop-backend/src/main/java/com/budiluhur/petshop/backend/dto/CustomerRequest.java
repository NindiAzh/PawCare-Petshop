package com.budiluhur.petshop.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CustomerRequest(

        @NotBlank(message = "Nama pelanggan wajib diisi.")
        @Size(
                max = 150,
                message = "Nama pelanggan maksimal 150 karakter."
        )
        String name,

        @NotBlank(message = "Nomor telepon wajib diisi.")
        @Size(
                max = 30,
                message = "Nomor telepon maksimal 30 karakter."
        )
        String phone,

        @Email(message = "Format email tidak valid.")
        @Size(
                max = 150,
                message = "Email maksimal 150 karakter."
        )
        String email,

        @NotNull(message = "Status aktif wajib diisi.")
        Boolean active

) {
}