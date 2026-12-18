package com.budiluhur.petshop.backend.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SalesOrderRequest(

    @NotNull(message = "Pelanggan wajib dipilih.")
    @Positive(message = "ID pelanggan harus lebih dari 0.")
    Long customerId,

    @NotEmpty(
        message = "Pesanan harus memiliki minimal satu produk."
    )
    List<
        @NotNull(message = "Rincian produk tidak boleh null.")
        @Valid SalesOrderItemRequest
    > items,

    @Size(
        max = 1000,
        message = "Catatan maksimal 1000 karakter."
    )
    String notes

) {
}