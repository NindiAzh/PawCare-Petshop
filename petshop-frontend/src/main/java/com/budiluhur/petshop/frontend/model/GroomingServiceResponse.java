package com.budiluhur.petshop.frontend.model;
import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GroomingServiceResponse {

    private Long id;
    private String serviceCode;
    private String name;
    private String petType;
    private BigDecimal price;
    private String description;
    private Boolean active;

    public GroomingServiceResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getServiceCode() {
        return serviceCode;
    }

    public void setServiceCode(String serviceCode) {
        this.serviceCode = serviceCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPetType() {
        return petType;
    }

    public void setPetType(String petType) {
        this.petType = petType;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public String getPetTypeLabel() {
        if (petType == null) {
            return "—";
        }

        return switch (petType) {
            case "CAT" -> "Kucing";
            case "DOG" -> "Anjing";
            case "BOTH" -> "Kucing & Anjing";
            default -> petType;
        };
    }

    public String getDescriptionLabel() {
        return description == null || description.isBlank()
                ? "—" : description.trim();
    }
}