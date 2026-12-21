package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.budiluhur.petshop.backend.entity.SalesOrder;
import com.budiluhur.petshop.backend.entity.SalesOrderItem;
import com.budiluhur.petshop.backend.model.FulfillmentType;
import com.budiluhur.petshop.backend.model.OrderStatus;
import com.budiluhur.petshop.backend.model.PaymentStatus;

public record SalesOrderResponse(
        Long id, String orderNumber, Long customerId, String customerName,
        String customerPhone, OrderStatus status, BigDecimal totalAmount,
        String notes, LocalDateTime createdAt, LocalDateTime updatedAt,
        LocalDateTime completedAt, List<SalesOrderItemResponse> items,
        FulfillmentType fulfillmentType, String deliveryAddress,
        BigDecimal subtotalAmount, BigDecimal deliveryFee,
        PaymentStatus paymentStatus, String paymentMethod,
        String paymentReference, String paymentReviewNote, LocalDateTime paidAt, String salesChannel) {

    public static SalesOrderResponse from(SalesOrder order, List<SalesOrderItem> orderItems) {
        List<SalesOrderItemResponse> items = orderItems.stream()
                .map(SalesOrderItemResponse::from).toList();
        BigDecimal subtotal = orderItems.stream().map(SalesOrderItem::getSubtotal)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
        return new SalesOrderResponse(order.getId(), order.getOrderNumber(),
                order.getCustomer().getId(), order.getCustomerNameSnapshot(),
                order.getCustomerPhoneSnapshot(), order.getStatus(), order.getTotalAmount(),
                order.getNotes(), order.getCreatedAt(), order.getUpdatedAt(),
                order.getCompletedAt(), items, order.getFulfillmentType(),
                order.getDeliveryAddress(), subtotal, order.getDeliveryFee(),
                order.getPaymentStatus(), order.getPaymentMethod(),
                order.getPaymentReference(), order.getPaymentReviewNote(), order.getPaidAt(), order.getSalesChannel());
    }
}