package com.budiluhur.petshop.frontend.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class AdminOrderForm {
    @NotNull(message = "Pilih pelanggan.")
    @Positive(message = "ID pelanggan harus lebih dari 0.")
    private Long customerId;
    @NotBlank(message = "Pilih pickup atau antar.")
    @Pattern(regexp = "PICKUP|DELIVERY", message = "Pilihan pengambilan tidak valid.")
    private String fulfillmentType = "PICKUP";
    @Size(max = 500, message = "Alamat maksimal 500 karakter.")
    private String deliveryAddress;
    @Size(max = 1000, message = "Catatan maksimal 1000 karakter.")
    private String notes;
    @NotBlank(message = "Pilih metode pembayaran.")
    @Pattern(regexp = "CASH|QRIS_MOCK|DRAFT", message = "Pilih tunai, QRIS, atau draf.")
    private String paymentMethod = "CASH";
    private BigDecimal cashReceived;
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String value) { paymentMethod = value; }
    public BigDecimal getCashReceived() { return cashReceived; }
    public void setCashReceived(BigDecimal value) { cashReceived = value; }
    @Valid
    @Size(max = 10, message = "Maksimal 10 jenis produk per pesanan.")
    private List<Item> items = new ArrayList<>();

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long value) { customerId = value; }
    public String getFulfillmentType() { return fulfillmentType; }
    public void setFulfillmentType(String value) { fulfillmentType = value; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String value) { deliveryAddress = value; }
    public String getNotes() { return notes; }
    public void setNotes(String value) { notes = value; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> value) { items = value == null ? new ArrayList<>() : value; }

    public static class Item {
        @Positive(message = "ID produk harus lebih dari 0.")
        private Long productId;
        @Positive(message = "Jumlah minimal 1.")
        private Integer quantity = 1;
        public Long getProductId() { return productId; }
        public void setProductId(Long value) { productId = value; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer value) { quantity = value; }
    }
}