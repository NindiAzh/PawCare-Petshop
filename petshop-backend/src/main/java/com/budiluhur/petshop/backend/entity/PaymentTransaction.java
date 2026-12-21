package com.budiluhur.petshop.backend.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Satu pembayaran penuh per transaksi; tidak memuat token kepemilikan publik. */
@Entity
@Table(name = "payment_transactions", uniqueConstraints = {
    @UniqueConstraint(name = "uk_payment_number", columnNames = "payment_number"),
    @UniqueConstraint(name = "uk_payment_subject", columnNames = {"subject_type", "subject_id"})
}, indexes = {
    @Index(name = "idx_payment_expiry", columnList = "status,expires_at"),
    @Index(name = "idx_payment_paid_at", columnList = "status,paid_at")
})
public class PaymentTransaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "payment_number", nullable = false, length = 48)
    private String paymentNumber;
    @Column(name = "subject_type", nullable = false, length = 12, updatable = false)
    private String subjectType;
    @Column(name = "subject_id", nullable = false, updatable = false)
    private Long subjectId;
    @Column(name = "subject_number", nullable = false, length = 40, updatable = false)
    private String subjectNumber;
    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false, length = 16)
    private String status;
    @Column(nullable = false, length = 20)
    private String method;
    @Column(nullable = false, length = 12)
    private String source;
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
    @Column(name = "paid_at")
    private LocalDateTime paidAt;
    @Column(name = "cash_received", precision = 19, scale = 2)
    private BigDecimal cashReceived;
    @Column(name = "cash_change", precision = 19, scale = 2)
    private BigDecimal cashChange;

    public PaymentTransaction() { }
    public Long getId() { return id; }
    public String getPaymentNumber() { return paymentNumber; }
    public void setPaymentNumber(String value) { paymentNumber = value; }
    public String getSubjectType() { return subjectType; }
    public void setSubjectType(String value) { subjectType = value; }
    public Long getSubjectId() { return subjectId; }
    public void setSubjectId(Long value) { subjectId = value; }
    public String getSubjectNumber() { return subjectNumber; }
    public void setSubjectNumber(String value) { subjectNumber = value; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String value) { customerName = value; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal value) { amount = value; }
    public String getStatus() { return status; }
    public void setStatus(String value) { status = value; }
    public String getMethod() { return method; }
    public void setMethod(String value) { method = value; }
    public String getSource() { return source; }
    public void setSource(String value) { source = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime value) { createdAt = value; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime value) { expiresAt = value; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime value) { paidAt = value; }
    public BigDecimal getCashReceived() { return cashReceived; }
    public void setCashReceived(BigDecimal value) { cashReceived = value; }
    public BigDecimal getCashChange() { return cashChange; }
    public void setCashChange(BigDecimal value) { cashChange = value; }
}