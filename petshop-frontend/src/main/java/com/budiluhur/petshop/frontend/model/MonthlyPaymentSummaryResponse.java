package com.budiluhur.petshop.frontend.model;


import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MonthlyPaymentSummaryResponse(
        int year,
        int month,
        BigDecimal qrisAmount,
        BigDecimal cashAmount,
        BigDecimal totalAmount,
        BigDecimal otherAmount,
        int firstPaymentYear) {

    public int getYear() {
        return year;
    }

    public int getMonth() {
        return month;
    }

    public BigDecimal getQrisAmount() {
        return qrisAmount;
    }

    public BigDecimal getCashAmount() {
        return cashAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public BigDecimal getOtherAmount() {
        return otherAmount;
    }

    public int getFirstPaymentYear() {
        return firstPaymentYear;
    }
}