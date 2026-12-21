package com.budiluhur.petshop.backend.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.budiluhur.petshop.backend.model.FulfillmentType;
import com.budiluhur.petshop.backend.model.OrderStatus;
import com.budiluhur.petshop.backend.model.PaymentStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "sales_orders", uniqueConstraints = {
    @UniqueConstraint(name = "uk_sales_orders_number", columnNames = "order_number"),
    @UniqueConstraint(name = "uk_sales_orders_public_token", columnNames = "public_token_hash")
})
public class SalesOrder {

    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Jakarta");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, length = 40, updatable = false)
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_sales_orders_customer"))
    private Customer customer;

    @Column(name = "customer_name_snapshot", nullable = false, length = 150)
    private String customerNameSnapshot;

    @Column(name = "customer_phone_snapshot", nullable = false, length = 20)
    private String customerPhoneSnapshot;

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "sales_channel", length = 12)
    private String salesChannel;

    @Column(name = "payment_method", length = 20)
    private String paymentMethod;

    // Kolom baru nullable agar transaksi lama tetap dapat dibaca.
    @Enumerated(EnumType.STRING) @Column(name = "fulfillment_type", length = 20)
    private FulfillmentType fulfillmentType;

    @Column(name = "delivery_address", length = 500)
    private String deliveryAddress;

    @Column(name = "delivery_fee", precision = 19, scale = 2)
    private BigDecimal deliveryFee;

    @Enumerated(EnumType.STRING) @Column(name = "payment_status", length = 30)
    private PaymentStatus paymentStatus;

    @Column(name = "payment_reference", length = 100)
    private String paymentReference;

    @Column(name = "payment_review_note", length = 500)
    private String paymentReviewNote;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "public_token_hash", length = 64)
    private String publicTokenHash;

    @Column(name = "request_fingerprint", length = 64)
    private String requestFingerprint;

    // Header dipertahankan sebagai penanda retry; rincian dapat dihapus.
    @Column(name = "deleted")
    private Boolean deleted = false;

    public SalesOrder() { }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now(APP_ZONE);
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() { this.updatedAt = LocalDateTime.now(APP_ZONE); }
    public void markUpdated() { this.updatedAt = LocalDateTime.now(APP_ZONE); }

    public Long getId() { return id; }
    public String getSalesChannel() { return salesChannel == null ? "LEGACY" : salesChannel; }
    public void setSalesChannel(String value) { salesChannel = value; }
    public String getPaymentMethod() {
        return paymentMethod == null ? (getPaymentStatus() == PaymentStatus.PAID
                ? "LEGACY_MANUAL" : "NOT_RECORDED") : paymentMethod;
    }
    public void setPaymentMethod(String value) { paymentMethod = value; }
    public String getOrderNumber() { return orderNumber; }
    public void setOrderNumber(String value) { this.orderNumber = value; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer value) { this.customer = value; }
    public String getCustomerNameSnapshot() { return customerNameSnapshot; }
    public void setCustomerNameSnapshot(String value) { this.customerNameSnapshot = value; }
    public String getCustomerPhoneSnapshot() { return customerPhoneSnapshot; }
    public void setCustomerPhoneSnapshot(String value) { this.customerPhoneSnapshot = value; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus value) { this.status = value; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal value) { this.totalAmount = value; }
    public String getNotes() { return notes; }
    public void setNotes(String value) { this.notes = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime value) { this.completedAt = value; }
    public FulfillmentType getFulfillmentType() { return fulfillmentType; }
    public void setFulfillmentType(FulfillmentType value) { this.fulfillmentType = value; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String value) { this.deliveryAddress = value; }
    public BigDecimal getDeliveryFee() {
        return deliveryFee == null ? new BigDecimal("0.00") : deliveryFee;
    }
    public void setDeliveryFee(BigDecimal value) { this.deliveryFee = value; }
    public PaymentStatus getPaymentStatus() {
        return paymentStatus == null ? PaymentStatus.NOT_RECORDED : paymentStatus;
    }
    public void setPaymentStatus(PaymentStatus value) { this.paymentStatus = value; }
    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String value) { this.paymentReference = value; }
    public String getPaymentReviewNote() { return paymentReviewNote; }
    public void setPaymentReviewNote(String value) { this.paymentReviewNote = value; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime value) { this.paidAt = value; }
    public String getPublicTokenHash() { return publicTokenHash; }
    public void setPublicTokenHash(String value) { this.publicTokenHash = value; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public void setRequestFingerprint(String value) { this.requestFingerprint = value; }
    public boolean isDeleted() { return Boolean.TRUE.equals(deleted); }
    public void setDeleted(boolean value) { this.deleted = value; }
}