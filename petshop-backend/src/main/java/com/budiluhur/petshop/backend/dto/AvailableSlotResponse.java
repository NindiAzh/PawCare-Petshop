package com.budiluhur.petshop.backend.dto;

import com.budiluhur.petshop.backend.model.GroomingSlot;

public record AvailableSlotResponse(

        String slotCode,
        String label,
        boolean available

) {

    public static AvailableSlotResponse from(
            GroomingSlot slot,
            boolean available
    ) {
        return new AvailableSlotResponse(
                slot.getCode(),
                slot.getLabel(),
                available
        );
    }
}