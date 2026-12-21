package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentSummaryResponse(
        BigDecimal totalPaidAmount, BigDecimal totalProductAmount,
        BigDecimal totalGroomingAmount, BigDecimal qrisAmount,
        BigDecimal cashAmount, BigDecimal legacyAmount,
        BigDecimal onlineAmount, BigDecimal offlineAmount,
        BigDecimal todayAmount, long paidCount, long todayCount,
        OffsetDateTime serverNow) {
    public BigDecimal getTotalPaidAmount() { return totalPaidAmount; }
    public BigDecimal getTotalProductAmount() { return totalProductAmount; }
    public BigDecimal getTotalGroomingAmount() { return totalGroomingAmount; }
    public BigDecimal getQrisAmount() { return qrisAmount; }
    public BigDecimal getCashAmount() { return cashAmount; }
    public BigDecimal getLegacyAmount() { return legacyAmount; }
    public BigDecimal getOnlineAmount() { return onlineAmount; }
    public BigDecimal getOfflineAmount() { return offlineAmount; }
    public BigDecimal getTodayAmount() { return todayAmount; }
    public long getPaidCount() { return paidCount; }
    public long getTodayCount() { return todayCount; }
}