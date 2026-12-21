package com.budiluhur.petshop.frontend.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CustomerForm {

    @NotBlank(message = "Nama pelanggan wajib diisi.")
    @Size(max = 150, message = "Nama pelanggan maksimal 150 karakter.")
    private String name;

    @NotBlank(message = "Nomor telepon wajib diisi.")
    @Size(max = 20, message = "Nomor telepon maksimal 20 karakter.")
    @Pattern(regexp = "[0-9]+",
            message = "Nomor telepon hanya boleh berisi angka.")
    private String phone;

    @Email(message = "Format email tidak valid.")
    @Size(max = 150, message = "Email maksimal 150 karakter.")
    private String email;

    @NotNull(message = "Status aktif wajib ditentukan.")
    private Boolean active = Boolean.TRUE;

    public CustomerForm() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}