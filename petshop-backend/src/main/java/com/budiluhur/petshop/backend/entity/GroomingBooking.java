package com.budiluhur.petshop.backend.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.budiluhur.petshop.backend.model.BookingStatus;
import com.budiluhur.petshop.backend.model.GroomingSlot;
import com.budiluhur.petshop.backend.model.PetType;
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
@Table(
    name = "grooming_bookings",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_grooming_bookings_number",
            columnNames = "booking_number"
        ),
        @UniqueConstraint(
            name = "uk_grooming_bookings_active_slot",
            columnNames = "active_slot_key"
        ),
        @UniqueConstraint(
            name = "uk_grooming_bookings_public_token",
            columnNames = "public_token_hash"
        )
    }
)
public class GroomingBooking {

    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_number", nullable = false, length = 40,
            updatable = false)
    private String bookingNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "customer_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_grooming_bookings_customer")
    )
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "service_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_grooming_bookings_service")
    )
    private GroomingServiceEntity groomingService;

    @Column(name = "customer_name_snapshot", nullable = false, length = 150)
    private String customerNameSnapshot;

    @Column(name = "customer_phone_snapshot", nullable = false, length = 20)
    private String customerPhoneSnapshot;

    @Column(name = "service_name_snapshot", nullable = false, length = 150)
    private String serviceNameSnapshot;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal price;

    @Column(name = "pet_name", nullable = false, length = 100)
    private String petName;

    @Enumerated(EnumType.STRING)
    @Column(name = "pet_type", nullable = false, length = 20)
    private PetType petType;

    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    @Column(name = "slot_code", nullable = false, length = 4)
    private String slotCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    @Column(name = "active_slot_key", length = 32)
    private String activeSlotKey;

    @Column(length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "customer_email_snapshot", length = 150)
    private String customerEmailSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.NOT_RECORDED;

    @Column(name = "payment_expires_at")
    private LocalDateTime paymentExpiresAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "public_token_hash", length = 64)
    private String publicTokenHash;

    @Column(name = "request_fingerprint", length = 64)
    private String requestFingerprint;

    @Column(name = "deleted")
    private Boolean deleted = false;

    public GroomingBooking() {
    }

    @PrePersist
    protected void onCreate() {
        synchronizeActiveSlotKey();

        LocalDateTime now = LocalDateTime.now(ZONE);
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        synchronizeActiveSlotKey();
        updatedAt = LocalDateTime.now(ZONE);
    }

    // Pemeriksaan jadwal yang sudah berlalu dilakukan di service,
    // supaya booking lama tetap dapat dibatalkan atau diselesaikan.
    private void synchronizeActiveSlotKey() {
        if (bookingDate == null) {
            throw new IllegalStateException("Tanggal booking wajib diisi.");
        }

        if (GroomingSlot.fromCode(slotCode).isEmpty()) {
            throw new IllegalStateException("Kode slot grooming tidak valid.");
        }

        if (status == null) {
            throw new IllegalStateException("Status booking wajib diisi.");
        }

        if (petType != PetType.CAT && petType != PetType.DOG) {
            throw new IllegalStateException(
                "Jenis hewan untuk booking harus CAT atau DOG."
            );
        }

        activeSlotKey = status == BookingStatus.CANCELLED || Boolean.TRUE.equals(deleted)
            ? null
            : bookingDate + "_" + slotCode;
    }

    public void markUpdated() {
        updatedAt = LocalDateTime.now(ZONE);
    }

    public Long getId() {
        return id;
    }

    public String getBookingNumber() {
        return bookingNumber;
    }

    public void setBookingNumber(String bookingNumber) {
        this.bookingNumber = bookingNumber;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public GroomingServiceEntity getGroomingService() {
        return groomingService;
    }

    public void setGroomingService(GroomingServiceEntity groomingService) {
        this.groomingService = groomingService;
    }

    public String getCustomerNameSnapshot() {
        return customerNameSnapshot;
    }

    public void setCustomerNameSnapshot(String customerNameSnapshot) {
        this.customerNameSnapshot = customerNameSnapshot;
    }

    public String getCustomerPhoneSnapshot() {
        return customerPhoneSnapshot;
    }

    public void setCustomerPhoneSnapshot(String customerPhoneSnapshot) {
        this.customerPhoneSnapshot = customerPhoneSnapshot;
    }

    public String getServiceNameSnapshot() {
        return serviceNameSnapshot;
    }

    public void setServiceNameSnapshot(String serviceNameSnapshot) {
        this.serviceNameSnapshot = serviceNameSnapshot;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getPetName() {
        return petName;
    }

    public void setPetName(String petName) {
        this.petName = petName;
    }

    public PetType getPetType() {
        return petType;
    }

    public void setPetType(PetType petType) {
        this.petType = petType;
    }

    public LocalDate getBookingDate() {
        return bookingDate;
    }

    public void setBookingDate(LocalDate bookingDate) {
        this.bookingDate = bookingDate;
    }

    public String getSlotCode() {
        return slotCode;
    }

    public void setSlotCode(String slotCode) {
        this.slotCode = slotCode;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public String getActiveSlotKey() {
        return activeSlotKey;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
    public String getCustomerEmailSnapshot() { return customerEmailSnapshot; }
    public void setCustomerEmailSnapshot(String value) { customerEmailSnapshot = value; }
    public PaymentStatus getPaymentStatus() { return paymentStatus == null ? PaymentStatus.NOT_RECORDED : paymentStatus; }
    public void setPaymentStatus(PaymentStatus value) { paymentStatus = value; }
    public LocalDateTime getPaymentExpiresAt() { return paymentExpiresAt; }
    public void setPaymentExpiresAt(LocalDateTime value) { paymentExpiresAt = value; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime value) { paidAt = value; }
    public String getPublicTokenHash() { return publicTokenHash; }
    public void setPublicTokenHash(String value) { publicTokenHash = value; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public void setRequestFingerprint(String value) { requestFingerprint = value; }
    public boolean isDeleted() { return Boolean.TRUE.equals(deleted); }
    public void setDeleted(boolean value) { deleted = value; }
}