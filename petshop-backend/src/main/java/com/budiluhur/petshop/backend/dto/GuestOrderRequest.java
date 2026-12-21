package com.budiluhur.petshop.backend.dto;

import java.util.List;

import com.budiluhur.petshop.backend.model.FulfillmentType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GuestOrderRequest(

    @NotBlank
    @Pattern(
        regexp = "[0-9a-f]{64}"
    )
    String checkoutToken,

    @NotBlank(
        message = "Nama wajib diisi."
    )
    @Size(
        max = 150
    )
    String customerName,

    @NotBlank(
        message = "Telepon wajib diisi."
    )
    @Size(
        max = 30
    )
    String customerPhone,

    @NotEmpty(
        message = "Keranjang kosong."
    )
    List<
        @NotNull
        @Valid SalesOrderItemRequest
    > items,

    @Size(
        max = 1000
    )
    String notes,

    @NotNull(
        message = "Pilih ambil di toko atau diantar."
    )
    FulfillmentType fulfillmentType,

    @Size(
        max = 500
    )
    String deliveryAddress

) {
}