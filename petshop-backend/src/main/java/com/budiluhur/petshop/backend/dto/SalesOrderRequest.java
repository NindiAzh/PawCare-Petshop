package com.budiluhur.petshop.backend.dto;

import java.util.List;

import com.budiluhur.petshop.backend.model.FulfillmentType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SalesOrderRequest(

    @NotNull(
        message = "Pelanggan wajib dipilih."
    )
    @Positive(
        message = "ID pelanggan harus lebih dari 0."
    )
    Long customerId,

    @NotEmpty(
        message = "Pesanan harus memiliki minimal satu produk."
    )
    List<
        @NotNull(
            message = "Rincian produk tidak boleh null."
        )
        @Valid SalesOrderItemRequest
    > items,

    @Size(
        max = 1000,
        message = "Catatan maksimal 1000 karakter."
    )
    String notes,

    FulfillmentType fulfillmentType,

    @Size(
        max = 500,
        message = "Alamat maksimal 500 karakter."
    )
    String deliveryAddress

) {

    /*
     * Constructor ini mempertahankan pemanggilan lama
     * yang hanya mengirim customerId, items, dan notes.
     */
    public SalesOrderRequest(
            Long customerId,
            List<SalesOrderItemRequest> items,
            String notes) {

        this(
            customerId,
            items,
            notes,
            FulfillmentType.PICKUP,
            null
        );
    }
}