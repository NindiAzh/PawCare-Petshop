package com.budiluhur.petshop.backend.dto;

import java.time.LocalDate;
import com.budiluhur.petshop.backend.model.PetType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record GuestBookingRequest(
        @NotBlank(message = "Nama pelanggan wajib diisi.") @Size(max = 150) String customerName,
        @NotBlank(message = "Nomor telepon wajib diisi.") @Size(max = 30) String customerPhone,
        @NotNull @Positive Long serviceId,
        @NotBlank(message = "Nama hewan wajib diisi.") @Size(max = 100) String petName,
        @NotNull PetType petType,
        @NotNull LocalDate bookingDate,
        @NotBlank @Pattern(regexp = "0900|1100|1300|1500") String slotCode,
        @Size(max = 1000) String notes,
        @NotBlank(message = "Email wajib diisi.")
        @Email(message = "Format email tidak valid.") @Size(max = 150) String customerEmail,
        @NotBlank @Pattern(regexp = "[0-9a-f]{64}", message = "Token booking tidak valid. Muat ulang formulir.") String bookingToken) { }