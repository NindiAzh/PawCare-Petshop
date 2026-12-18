package com.budiluhur.petshop.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.budiluhur.petshop.backend.entity.GroomingServiceEntity;
import com.budiluhur.petshop.backend.model.PetType;

public record GroomingServiceResponse(
        Long id,
        String serviceCode,
        String name,
        PetType petType,
        BigDecimal price,
        String description,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static GroomingServiceResponse from(
            GroomingServiceEntity service
    ) {
        return new GroomingServiceResponse(
                service.getId(),
                service.getServiceCode(),
                service.getName(),
                service.getPetType(),
                service.getPrice(),
                service.getDescription(),
                service.getActive(),
                service.getCreatedAt(),
                service.getUpdatedAt()
        );
    }
}