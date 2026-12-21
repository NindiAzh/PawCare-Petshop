package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.budiluhur.petshop.backend.dto.CheckoutOptionsResponse;
import com.budiluhur.petshop.backend.exception.ServiceException;

@Component
public class OrderPolicy {
    private final BigDecimal deliveryFee;

    public OrderPolicy(@Value("${pawcare.delivery-fee:${DELIVERY_FEE:0}}") BigDecimal deliveryFee) {
        if (deliveryFee == null || deliveryFee.signum() < 0
                || deliveryFee.compareTo(new BigDecimal("99999999999999999.99")) > 0) {
            throw new IllegalArgumentException("DELIVERY_FEE harus berupa nilai nonnegatif yang valid.");
        }
        try {
            this.deliveryFee = deliveryFee.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("DELIVERY_FEE maksimal dua angka desimal.");
        }
    }

    public BigDecimal deliveryFee() { return deliveryFee; }

    public CheckoutOptionsResponse options() {
        return new CheckoutOptionsResponse(new BigDecimal("0.00"), deliveryFee, "QRIS_MOCK");
    }

    public String deliveryAddress(String value) {
        String address = value == null ? "" : value.trim();
        if (address.length() < 10 || address.length() > 500) {
            throw new ServiceException("Alamat pengantaran harus 10-500 karakter.");
        }
        return address;
    }
}