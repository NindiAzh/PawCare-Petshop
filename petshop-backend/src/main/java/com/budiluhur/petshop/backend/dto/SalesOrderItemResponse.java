package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;

import com.budiluhur.petshop.backend.entity.SalesOrderItem;

public record SalesOrderItemResponse(

    Long id,
    Long productId,
    String productName,
    BigDecimal unitPrice,
    Integer quantity,
    BigDecimal subtotal

) {

    public static SalesOrderItemResponse from(
            SalesOrderItem item) {

        return new SalesOrderItemResponse(
            item.getId(),
            item.getProduct().getId(),
            item.getProductNameSnapshot(),
            item.getUnitPrice(),
            item.getQuantity(),
            item.getSubtotal()
        );
    }
}