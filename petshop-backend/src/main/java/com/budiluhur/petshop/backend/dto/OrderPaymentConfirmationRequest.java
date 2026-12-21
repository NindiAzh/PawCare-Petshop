package com.budiluhur.petshop.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderPaymentConfirmationRequest(

    @NotBlank(
        message = "Referensi pembayaran wajib diisi."
    )
    @Size(
        min = 3,
        max = 100,
        message = "Referensi pembayaran 3-100 karakter."
    )
    String paymentReference

) {
}