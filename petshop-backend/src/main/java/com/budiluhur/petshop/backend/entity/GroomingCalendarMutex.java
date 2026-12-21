package com.budiluhur.petshop.backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "grooming_calendar_mutex")
public class GroomingCalendarMutex {
    @Id
    private Long id;
    public GroomingCalendarMutex() { }
    public Long getId() { return id; }
}