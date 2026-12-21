package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GroomingBookingResponse(
        Long id,
        String bookingNumber,
        Long customerId,
        String customerName,
        String customerPhone,
        Long serviceId,
        String serviceName,
        String petName,
        String petType,
        LocalDate bookingDate,
        String slotCode,
        String slotLabel,
        BigDecimal price,
        String status,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime completedAt,
        String customerEmail,
        String paymentStatus,
        OffsetDateTime paymentExpiresAt,
        OffsetDateTime paidAt) {

    public String getCustomerEmail() { return customerEmail; }
    public String getPaymentStatus() { return paymentStatus; }
    public OffsetDateTime getPaymentExpiresAt() { return paymentExpiresAt; }
    public OffsetDateTime getPaidAt() { return paidAt; }
    @JsonIgnore public String getPaymentStatusLabel() {
        if (paymentStatus == null) return "Belum tercatat";
        return switch (paymentStatus) {
            case "PAID" -> "Lunas";
            case "UNPAID", "PENDING" -> "Menunggu pembayaran";
            case "EXPIRED" -> "Waktu pembayaran habis";
            case "CANCELLED" -> "Dibatalkan";
            default -> "Belum tercatat";
        };
    }
    public Long getId() { return id; }
    public String getBookingNumber() { return bookingNumber; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerPhone() { return customerPhone; }
    public Long getServiceId() { return serviceId; }
    public String getServiceName() { return serviceName; }
    public String getPetName() { return petName; }
    public String getPetType() { return petType; }
    public LocalDate getBookingDate() { return bookingDate; }
    public String getSlotCode() { return slotCode; }
    public String getSlotLabel() { return slotLabel; }
    public BigDecimal getPrice() { return price; }
    public String getStatus() { return status; }
    public String getNotes() { return notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }

    @JsonIgnore
    public String getStatusLabel() {
        if (status == null) return "-";
        return switch (status) {
            case "PENDING" -> "Menunggu pembayaran";
            case "CONFIRMED" -> "Jadwal terkonfirmasi";
            case "COMPLETED" -> "Selesai";
            case "CANCELLED" -> "Dibatalkan";
            default -> status;
        };
    }

    @JsonIgnore
    public String getPetTypeLabel() {
        if (petType == null) return "-";
        return switch (petType) {
            case "CAT" -> "Kucing";
            case "DOG" -> "Anjing";
            default -> petType;
        };
    }

    public boolean canEdit() { return "PENDING".equals(status) && !"PAID".equals(paymentStatus); }
    public boolean canConfirm() { return "PENDING".equals(status) && "PAID".equals(paymentStatus); }
    public boolean canComplete() { return "CONFIRMED".equals(status) && "PAID".equals(paymentStatus); }
    public boolean canCancel() {
        return !"PAID".equals(paymentStatus) && ("PENDING".equals(status) || "CONFIRMED".equals(status));
    }
    public boolean canDelete() {
        return !"PAID".equals(paymentStatus) && ("PENDING".equals(status) || "CANCELLED".equals(status));
    }

    @JsonIgnore public boolean isCanEdit() { return canEdit(); }
    @JsonIgnore public boolean isCanConfirm() { return canConfirm(); }
    @JsonIgnore public boolean isCanComplete() { return canComplete(); }
    @JsonIgnore public boolean isCanCancel() { return canCancel(); }
    @JsonIgnore public boolean isCanDelete() { return canDelete(); }
}