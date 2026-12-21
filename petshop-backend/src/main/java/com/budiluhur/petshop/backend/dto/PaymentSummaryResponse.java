package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PaymentSummaryResponse(BigDecimal totalPaidAmount,
        BigDecimal totalProductAmount, BigDecimal totalGroomingAmount,
        BigDecimal qrisAmount, BigDecimal cashAmount, BigDecimal legacyAmount,
        BigDecimal onlineAmount, BigDecimal offlineAmount, BigDecimal todayAmount,
        long paidCount, long todayCount, OffsetDateTime serverNow) { }