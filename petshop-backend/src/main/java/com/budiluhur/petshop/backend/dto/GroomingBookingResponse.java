package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.budiluhur.petshop.backend.entity.GroomingBooking;
import com.budiluhur.petshop.backend.model.BookingStatus;
import com.budiluhur.petshop.backend.model.GroomingSlot;
import com.budiluhur.petshop.backend.model.PetType;

public record GroomingBookingResponse(

        Long id,
        String bookingNumber,
        Long customerId,
        String customerName,
        String customerPhone,
        Long serviceId,
        String serviceName,
        String petName,
        PetType petType,
        LocalDate bookingDate,
        String slotCode,
        String slotLabel,
        BigDecimal price,
        BookingStatus status,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime completedAt

) {

    public static GroomingBookingResponse from(GroomingBooking booking) {
        GroomingSlot slot = GroomingSlot.fromCode(booking.getSlotCode())
                .orElseThrow(() -> new IllegalStateException(
                        "Kode slot booking yang tersimpan tidak valid."
                ));

        return new GroomingBookingResponse(
                booking.getId(),
                booking.getBookingNumber(),
                booking.getCustomer().getId(),
                booking.getCustomerNameSnapshot(),
                booking.getCustomerPhoneSnapshot(),
                booking.getGroomingService().getId(),
                booking.getServiceNameSnapshot(),
                booking.getPetName(),
                booking.getPetType(),
                booking.getBookingDate(),
                booking.getSlotCode(),
                slot.getLabel(),
                booking.getPrice(),
                booking.getStatus(),
                booking.getNotes(),
                booking.getCreatedAt(),
                booking.getUpdatedAt(),
                booking.getCompletedAt()
        );
    }
}