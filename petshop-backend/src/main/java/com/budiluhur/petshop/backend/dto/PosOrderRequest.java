package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.util.List;
import com.budiluhur.petshop.backend.model.FulfillmentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PosOrderRequest(
        @NotNull @Positive Long customerId,
        @NotEmpty List<@NotNull @Valid SalesOrderItemRequest> items,
        @Size(max = 1000) String notes,
        FulfillmentType fulfillmentType,
        @Size(max = 500) String deliveryAddress,
        @NotBlank @Pattern(regexp = "CASH|QRIS_MOCK") String paymentMethod,
        @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal cashReceived,
        @NotBlank @Pattern(regexp = "[0-9a-f]{64}") String checkoutToken) { }