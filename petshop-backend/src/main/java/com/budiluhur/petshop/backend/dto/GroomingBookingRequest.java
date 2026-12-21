package com.budiluhur.petshop.backend.dto;

import java.time.LocalDate;
import com.budiluhur.petshop.backend.model.PetType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record GroomingBookingRequest(
        @NotNull @Positive Long customerId,
        @NotNull @Positive Long serviceId,
        @NotBlank @Size(max = 100) String petName,
        @NotNull PetType petType,
        @NotNull LocalDate bookingDate,
        @NotBlank @Pattern(regexp = "0900|1100|1300|1500") String slotCode,
        @Size(max = 1000) String notes,
        @Email(message = "Format email tidak valid.") @Size(max = 150) String customerEmail) {
    public GroomingBookingRequest(Long customerId, Long serviceId, String petName, PetType petType,
            LocalDate bookingDate, String slotCode, String notes) {
        this(customerId, serviceId, petName, petType, bookingDate, slotCode, notes, null);
    }
}