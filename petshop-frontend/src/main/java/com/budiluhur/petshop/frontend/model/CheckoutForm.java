package com.budiluhur.petshop.frontend.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CheckoutForm {

    @NotBlank(message = "Nama pelanggan wajib diisi.")
    @Size(max = 150, message = "Nama maksimal 150 karakter.")
    private String customerName;

    @NotBlank(message = "Nomor telepon wajib diisi.")
    @Size(max = 25, message = "Nomor telepon terlalu panjang.")
    private String customerPhone;

    @NotBlank(message = "Pilih pickup atau antar.")
    @Pattern(
        regexp = "PICKUP|DELIVERY",
        message = "Pilihan pengambilan tidak valid."
    )
    private String fulfillmentType = "PICKUP";

    @Size(max = 500, message = "Alamat maksimal 500 karakter.")
    private String deliveryAddress;

    @Size(max = 1000, message = "Catatan maksimal 1000 karakter.")
    private String notes;

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String value) {
        customerName = value;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String value) {
        customerPhone = value;
    }

    public String getFulfillmentType() {
        return fulfillmentType;
    }

    public void setFulfillmentType(String value) {
        fulfillmentType = value;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String value) {
        deliveryAddress = value;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String value) {
        notes = value;
    }
}