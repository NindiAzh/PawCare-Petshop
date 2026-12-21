package com.budiluhur.petshop.backend.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record GroomingScheduleRequest(
        @NotNull(message = "Tanggal wajib dipilih.") LocalDate date,
        @NotNull(message = "Jam wajib dipilih.")
        @Pattern(regexp = "0900|1100|1300|1500", message = "Kode jam tidak valid.") String slotCode,
        @NotNull(message = "Status buka/tutup wajib diisi.") Boolean closed) { }