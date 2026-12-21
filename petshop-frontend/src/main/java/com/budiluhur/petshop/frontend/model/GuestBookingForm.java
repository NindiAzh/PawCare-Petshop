package com.budiluhur.petshop.frontend.model;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class GuestBookingForm {

    @NotBlank(message = "Nama pelanggan wajib diisi.")
    @Size(max = 150, message = "Nama pelanggan maksimal 150 karakter.")
    private String customerName;

    @NotBlank(message = "Nomor telepon wajib diisi.")
    @Size(max = 30, message = "Nomor telepon maksimal 30 karakter.")
    @Pattern(regexp = "[+0-9 ()-]+",
            message = "Gunakan angka, tanda +, spasi, tanda kurung, atau tanda hubung.")
    private String customerPhone;

    @NotBlank(message = "Email wajib diisi.")
    @Email(message = "Format email tidak valid.")
    @Size(max = 150, message = "Email maksimal 150 karakter.")
    private String customerEmail;

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String value) { customerEmail = value; }

    @NotNull(message = "Layanan grooming wajib dipilih.")
    @Positive(message = "Pilih layanan grooming yang tersedia.")
    private Long serviceId;

    @NotBlank(message = "Nama hewan wajib diisi.")
    @Size(max = 100, message = "Nama hewan maksimal 100 karakter.")
    private String petName;

    @NotBlank(message = "Jenis hewan wajib dipilih.")
    @Pattern(regexp = "CAT|DOG", message = "Pilih kucing atau anjing.")
    private String petType;

    @NotNull(message = "Tanggal booking wajib dipilih.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate bookingDate;

    @NotBlank(message = "Slot grooming wajib dipilih.")
    @Pattern(regexp = "0900|1100|1300|1500",
            message = "Pilih slot grooming yang tersedia.")
    private String slotCode;

    @Size(max = 1000, message = "Catatan maksimal 1000 karakter.")
    private String notes;

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public String getPetName() {
        return petName;
    }

    public void setPetName(String petName) {
        this.petName = petName;
    }

    public String getPetType() {
        return petType;
    }

    public void setPetType(String petType) {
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

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}