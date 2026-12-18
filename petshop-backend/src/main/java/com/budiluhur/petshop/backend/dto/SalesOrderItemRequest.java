package com.budiluhur.petshop.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SalesOrderItemRequest(

    @NotNull(message = "Produk wajib dipilih.")
    @Positive(message = "ID produk harus lebih dari 0.")
    Long productId,

    @NotNull(message = "Jumlah produk wajib diisi.")
    @Min(value = 1, message = "Jumlah produk minimal 1.")
    Integer quantity

) {
}