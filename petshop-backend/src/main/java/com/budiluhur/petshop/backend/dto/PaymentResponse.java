package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PaymentResponse(Long id, String paymentNumber, String subjectType,
        Long subjectId, String subjectNumber, String customerName, BigDecimal amount,
        String status, String method, String source, OffsetDateTime createdAt,
        OffsetDateTime expiresAt, OffsetDateTime paidAt, OffsetDateTime serverNow,
        String qrImageDataUri, BigDecimal cashReceived, BigDecimal cashChange) { }