package com.budiluhur.petshop.backend.dto;

import com.budiluhur.petshop.backend.model.OrderStatus;

import jakarta.validation.constraints.NotNull;

public record SalesOrderStatusRequest(

    @NotNull(message = "Status pesanan wajib diisi.")
    OrderStatus status

) {
}