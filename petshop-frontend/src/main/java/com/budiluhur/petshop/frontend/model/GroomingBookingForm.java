package com.budiluhur.petshop.frontend.model;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class GroomingBookingForm {

    @NotNull(message = "Pelanggan wajib dipilih.")
    @Positive(message = "ID pelanggan harus lebih besar dari 0.")
    private Long customerId;

    @Email(message = "Alamat email tidak valid.")
    @Size(max = 150, message = "Email maksimal 150 karakter.")
    private String customerEmail;

    @NotNull(message = "Layanan grooming wajib dipilih.")
    @Positive(message = "ID layanan harus lebih besar dari 0.")
    private Long serviceId;

    @NotBlank(message = "Nama hewan wajib diisi.")
    @Size(max = 100, message = "Nama hewan maksimal 100 karakter.")
    private String petName;

    @NotBlank(message = "Jenis hewan wajib dipilih.")
    @Pattern(regexp = "CAT|DOG", message = "Pilih Kucing atau Anjing.")
    private String petType;

    @NotNull(message = "Tanggal booking wajib diisi.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate bookingDate;

    @NotBlank(message = "Slot grooming wajib dipilih.")
    @Pattern(regexp = "0900|1100|1300|1500",
            message = "Pilih slot grooming yang tersedia.")
    private String slotCode;

    @Size(max = 1000, message = "Catatan maksimal 1000 karakter.")
    private String notes;

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String email) { this.customerEmail = email; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getServiceId() { return serviceId; }
    public void setServiceId(Long serviceId) { this.serviceId = serviceId; }
    public String getPetName() { return petName; }
    public void setPetName(String petName) { this.petName = petName; }
    public String getPetType() { return petType; }
    public void setPetType(String petType) { this.petType = petType; }
    public LocalDate getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDate bookingDate) { this.bookingDate = bookingDate; }
    public String getSlotCode() { return slotCode; }
    public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}