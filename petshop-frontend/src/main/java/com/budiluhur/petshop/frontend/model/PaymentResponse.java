package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentResponse(
        Long id, String paymentNumber, String subjectType, Long subjectId,
        String subjectNumber, String customerName, BigDecimal amount,
        String status, String method, String source,
        OffsetDateTime createdAt, OffsetDateTime expiresAt, OffsetDateTime paidAt,
        OffsetDateTime serverNow, String qrImageDataUri,
        BigDecimal cashReceived, BigDecimal cashChange) {

    public Long getId() { return id; }
    public String getPaymentNumber() { return paymentNumber; }
    public String getSubjectType() { return subjectType; }
    public Long getSubjectId() { return subjectId; }
    public String getSubjectNumber() { return subjectNumber; }
    public String getCustomerName() { return customerName; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getMethod() { return method; }
    public String getSource() { return source; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getPaidAt() { return paidAt; }
    public OffsetDateTime getServerNow() { return serverNow; }
    public String getQrImageDataUri() { return qrImageDataUri; }
    public BigDecimal getCashReceived() { return cashReceived; }
    public BigDecimal getCashChange() { return cashChange; }

    @JsonIgnore public String getStatusLabel() {
        return switch (status == null ? "" : status) {
            case "PENDING" -> "Menunggu pembayaran";
            case "PAID" -> "Lunas";
            case "EXPIRED" -> "Waktu pembayaran habis";
            case "CANCELLED" -> "Dibatalkan";
            default -> "Belum tercatat";
        };
    }
    @JsonIgnore
    public String getMethodLabel() {

        return switch (method == null ? "" : method) {
            case "QRIS_MOCK" -> "QRIS";
            case "CASH" -> "Tunai";
            case "LEGACY_MANUAL" -> "Pembayaran lama";
            default -> "Belum tercatat";
        };
    }
    @JsonIgnore public String getSourceLabel() {
        return switch (source == null ? "" : source) {
            case "ONLINE" -> "Website";
            case "OFFLINE" -> "Toko";
            default -> "Data lama";
        };
    }
    @JsonIgnore public String getSubjectLabel() { return "BOOKING".equals(subjectType) ? "Booking grooming" : "Produk"; }
    @JsonIgnore public boolean isCanPay() {
        return "PENDING".equals(status) && "QRIS_MOCK".equals(method)
                && expiresAt != null && serverNow != null && expiresAt.isAfter(serverNow);
    }
    @JsonIgnore public ZonedDateTime getExpiresAtWib() {
        return expiresAt == null ? null : expiresAt.atZoneSameInstant(ZoneId.of("Asia/Jakarta"));
    }
    @JsonIgnore public ZonedDateTime getPaidAtWib() {
        return paidAt == null ? null : paidAt.atZoneSameInstant(ZoneId.of("Asia/Jakarta"));
    }
}