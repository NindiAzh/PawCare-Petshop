package com.budiluhur.petshop.backend.dto;

import com.budiluhur.petshop.backend.model.FulfillmentType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrderPaymentReviewRequest(

    @NotNull(
        message = "Pilih hasil verifikasi."
    )
    Boolean approved,

    @NotBlank(
        message = "Catatan verifikasi wajib diisi."
    )
    @Size(
        min = 3,
        max = 500,
        message = "Catatan verifikasi 3-500 karakter."
    )
    String verificationNote,

    FulfillmentType fulfillmentType,

    @Size(
        max = 500,
        message = "Alamat pengantaran maksimal 500 karakter."
    )
    String deliveryAddress

) {

    public OrderPaymentReviewRequest(
            Boolean approved,
            String verificationNote) {

        this(
            approved,
            verificationNote,
            null,
            null
        );
    }
}