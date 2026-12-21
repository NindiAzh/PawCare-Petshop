package com.budiluhur.petshop.backend.controller;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.config.InternalOrderAccess;
import com.budiluhur.petshop.backend.dto.AvailableSlotResponse;
import com.budiluhur.petshop.backend.dto.GroomingScheduleRequest;
import com.budiluhur.petshop.backend.service.GroomingBookingService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/grooming-schedule")
public class GroomingScheduleController {
    private final GroomingBookingService service;
    private final InternalOrderAccess access;
    public GroomingScheduleController(GroomingBookingService service, InternalOrderAccess access) {
        this.service = service; this.access = access;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<List<AvailableSlotResponse>>> get(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        access.require(key);
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, "Success"), service.getAvailableSlots(date)));
    }
    @PutMapping
    public ResponseEntity<ApiResponse<List<AvailableSlotResponse>>> update(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody GroomingScheduleRequest request) {
        access.require(key);
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, "Jadwal diperbarui."), service.changeSchedule(request)));
    }
}