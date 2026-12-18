package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.budiluhur.petshop.backend.entity.SalesOrder;
import com.budiluhur.petshop.backend.entity.SalesOrderItem;
import com.budiluhur.petshop.backend.model.OrderStatus;

public record SalesOrderResponse(

    Long id,
    String orderNumber,
    Long customerId,
    String customerName,
    String customerPhone,
    OrderStatus status,
    BigDecimal totalAmount,
    String notes,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    LocalDateTime completedAt,
    List<SalesOrderItemResponse> items

) {

    public static SalesOrderResponse from(
            SalesOrder order,
            List<SalesOrderItem> orderItems) {

        List<SalesOrderItemResponse> itemResponses =
                orderItems.stream()
                    .map(SalesOrderItemResponse::from)
                    .toList();

        return new SalesOrderResponse(
            order.getId(),
            order.getOrderNumber(),
            order.getCustomer().getId(),
            order.getCustomerNameSnapshot(),
            order.getCustomerPhoneSnapshot(),
            order.getStatus(),
            order.getTotalAmount(),
            order.getNotes(),
            order.getCreatedAt(),
            order.getUpdatedAt(),
            order.getCompletedAt(),
            itemResponses
        );
    }
}