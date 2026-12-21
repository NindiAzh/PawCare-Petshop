package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;

public record CheckoutOptionsResponse(

    BigDecimal pickupFee,

    BigDecimal deliveryFee,

    String paymentMethod

) {
}