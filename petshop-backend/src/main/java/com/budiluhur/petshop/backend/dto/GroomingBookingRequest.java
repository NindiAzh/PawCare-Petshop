package com.budiluhur.petshop.backend.dto;

import java.time.LocalDate;

import com.budiluhur.petshop.backend.model.PetType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record GroomingBookingRequest(

        @NotNull(message = "ID pelanggan wajib diisi.")
        @Positive(message = "ID pelanggan harus lebih besar dari 0.")
        Long customerId,

        @NotNull(message = "ID layanan grooming wajib diisi.")
        @Positive(message = "ID layanan grooming harus lebih besar dari 0.")
        Long serviceId,

        @NotBlank(message = "Nama hewan wajib diisi.")
        @Size(max = 100, message = "Nama hewan maksimal 100 karakter.")
        String petName,

        @NotNull(message = "Jenis hewan wajib diisi.")
        PetType petType,

        @NotNull(message = "Tanggal booking wajib diisi.")
        LocalDate bookingDate,

        @NotBlank(message = "Kode slot wajib diisi.")
        @Pattern(
                regexp = "0900|1100|1300|1500",
                message = "Kode slot harus 0900, 1100, 1300, atau 1500."
        )
        String slotCode,

        @Size(max = 1000, message = "Catatan maksimal 1000 karakter.")
        String notes

) {
}