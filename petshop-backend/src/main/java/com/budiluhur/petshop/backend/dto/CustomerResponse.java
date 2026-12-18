package com.budiluhur.petshop.backend.dto;

import java.time.LocalDateTime;

import com.budiluhur.petshop.backend.entity.Customer;

public record CustomerResponse(
        Long id,
        String name,
        String phone,
        String email,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getActive(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}