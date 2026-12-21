package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SalesOrderResponse(Long id, String orderNumber, Long customerId,
        String customerName, String customerPhone, String status,
        BigDecimal totalAmount, String notes, LocalDateTime createdAt,
        LocalDateTime updatedAt, LocalDateTime completedAt, List<Item> items,
        String fulfillmentType, String deliveryAddress, BigDecimal subtotalAmount,
        BigDecimal deliveryFee, String paymentStatus, String paymentMethod,
        String paymentReference, String paymentReviewNote, LocalDateTime paidAt, String salesChannel) {

    public String getSalesChannel() { return salesChannel; }
    @JsonIgnore public String getSalesChannelLabel() { return "ONLINE".equals(salesChannel) ? "Website" : "OFFLINE".equals(salesChannel) ? "Toko" : "Data lama"; }

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerPhone() { return customerPhone; }
    public String getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getNotes() { return notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public List<Item> getItems() { return items; }
    public String getFulfillmentType() { return fulfillmentType; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public String getPaymentStatus() { return paymentStatus; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getPaymentReference() { return paymentReference; }
    public String getPaymentReviewNote() { return paymentReviewNote; }
    public LocalDateTime getPaidAt() { return paidAt; }

    @JsonIgnore public String getStatusLabel() {
        return switch (status == null ? "" : status) {
            case "PENDING" -> "Menunggu diproses";
            case "READY" -> fulfillmentType == null ? "Siap; metode penerimaan belum dicatat"
                    : "DELIVERY".equals(fulfillmentType) ? "Siap dikirim" : "Siap diambil";
            case "SHIPPED" -> "Dalam pengiriman";
            case "COMPLETED" -> "Selesai";
            case "CANCELLED" -> "Dibatalkan";
            default -> "Tidak diketahui";
        };
    }
    @JsonIgnore public String getPaymentStatusLabel() {
        return switch (paymentStatus == null ? "" : paymentStatus) {
            case "UNPAID" -> "Belum dibayar";
            case "PENDING_VERIFICATION" -> "Menunggu verifikasi admin";
            case "PAID" -> "Lunas";
            case "EXPIRED" -> "Waktu pembayaran habis";
            case "CANCELLED" -> "Dibatalkan";
            default -> "Belum dicatat (data lama)";
        };
    }
    @JsonIgnore public String getFulfillmentLabel() {
        return switch (fulfillmentType == null ? "" : fulfillmentType) {
            case "PICKUP" -> "Ambil di toko";
            case "DELIVERY" -> "Diantar";
            default -> "Belum dicatat (data lama)";
        };
    }
    @JsonIgnore public boolean isCanEdit() { return "PENDING".equals(status) && "UNPAID".equals(paymentStatus); }
    @JsonIgnore public boolean isCanDelete() { return ("PENDING".equals(status) || "CANCELLED".equals(status)) && ("UNPAID".equals(paymentStatus) || "EXPIRED".equals(paymentStatus) || "CANCELLED".equals(paymentStatus)); }
    @JsonIgnore public boolean isCanCancel() { return ("PENDING".equals(status) || "READY".equals(status)) && "UNPAID".equals(paymentStatus); }
    @JsonIgnore public boolean isCanReady() { return "PENDING".equals(status) && "PAID".equals(paymentStatus) && fulfillmentType != null; }
    @JsonIgnore public boolean isCanShip() { return "READY".equals(status) && "PAID".equals(paymentStatus) && "DELIVERY".equals(fulfillmentType); }
    @JsonIgnore public boolean isCanComplete() { return "PAID".equals(paymentStatus) && ("SHIPPED".equals(status) || ("READY".equals(status) && "PICKUP".equals(fulfillmentType))); }
    @JsonIgnore public boolean isCanSubmitPayment() { return "UNPAID".equals(paymentStatus) && !"CANCELLED".equals(status) && !"COMPLETED".equals(status); }
    @JsonIgnore public boolean isNeedsFulfillment() { return fulfillmentType == null && ("PENDING".equals(status) || "READY".equals(status) || "SHIPPED".equals(status)); }
    @JsonIgnore public boolean isCanReviewPayment() { return !"CANCELLED".equals(status) && ("UNPAID".equals(paymentStatus) || "PENDING_VERIFICATION".equals(paymentStatus) || "NOT_RECORDED".equals(paymentStatus) || ("PAID".equals(paymentStatus) && isNeedsFulfillment())); }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(Long id, Long productId, String productName,
            BigDecimal unitPrice, Integer quantity, BigDecimal subtotal) {
    public Long getId() { return id; }
        public Long getProductId() { return productId; }
        public String getProductName() { return productName; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public Integer getQuantity() { return quantity; }
        public BigDecimal getSubtotal() { return subtotal; }
    }
}