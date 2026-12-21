package com.budiluhur.petshop.backend.entity;

import java.time.LocalDate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "grooming_schedule_blocks", uniqueConstraints =
    @UniqueConstraint(name = "uk_grooming_schedule_slot", columnNames = {"schedule_date", "slot_code"}))
public class GroomingScheduleBlock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "schedule_date", nullable = false)
    private LocalDate scheduleDate;
    @Column(name = "slot_code", nullable = false, length = 4)
    private String slotCode;
    public GroomingScheduleBlock() { }
    public Long getId() { return id; }
    public LocalDate getScheduleDate() { return scheduleDate; }
    public void setScheduleDate(LocalDate value) { scheduleDate = value; }
    public String getSlotCode() { return slotCode; }
    public void setSlotCode(String value) { slotCode = value; }
}