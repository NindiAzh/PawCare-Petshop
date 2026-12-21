package com.budiluhur.petshop.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentPayRequest(
        @NotBlank(message = "Nomor pembayaran wajib diisi.")
        @Size(max = 48, message = "Nomor pembayaran tidak valid.") String paymentNumber) { }