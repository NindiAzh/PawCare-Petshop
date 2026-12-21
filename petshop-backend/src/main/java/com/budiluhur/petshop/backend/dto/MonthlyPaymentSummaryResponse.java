package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;

public record MonthlyPaymentSummaryResponse(
        int year,
        int month,
        BigDecimal qrisAmount,
        BigDecimal cashAmount,
        BigDecimal totalAmount,
        BigDecimal otherAmount,
        int firstPaymentYear) {
}