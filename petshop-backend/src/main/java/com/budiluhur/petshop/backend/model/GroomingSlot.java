package com.budiluhur.petshop.backend.model;

import java.time.LocalTime;
import java.util.Optional;

public enum GroomingSlot {

    SLOT_0900("0900", LocalTime.of(9, 0), LocalTime.of(11, 0)),
    SLOT_1100("1100", LocalTime.of(11, 0), LocalTime.of(13, 0)),
    SLOT_1300("1300", LocalTime.of(13, 0), LocalTime.of(15, 0)),
    SLOT_1500("1500", LocalTime.of(15, 0), LocalTime.of(17, 0));

    private final String code;
    private final LocalTime startTime;
    private final LocalTime endTime;

    GroomingSlot(String code, LocalTime startTime, LocalTime endTime) {
        this.code = code;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getCode() {
        return code;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getLabel() {
        return startTime + " - " + endTime;
    }

    public static Optional<GroomingSlot> fromCode(String code) {
        for (GroomingSlot slot : values()) {
            if (slot.code.equals(code)) {
                return Optional.of(slot);
            }
        }

        return Optional.empty();
    }
}