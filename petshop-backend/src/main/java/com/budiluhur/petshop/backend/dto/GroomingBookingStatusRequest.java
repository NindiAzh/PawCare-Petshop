package com.budiluhur.petshop.backend.dto;

import com.budiluhur.petshop.backend.model.BookingStatus;

import jakarta.validation.constraints.NotNull;

public record GroomingBookingStatusRequest(

        @NotNull(message = "Status booking wajib diisi.")
        BookingStatus status

) {
}