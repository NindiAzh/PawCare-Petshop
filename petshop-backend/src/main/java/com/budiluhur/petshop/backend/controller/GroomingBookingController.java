package com.budiluhur.petshop.backend.controller;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
import com.budiluhur.petshop.backend.dto.GroomingBookingRequest;
import com.budiluhur.petshop.backend.dto.GroomingBookingResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingStatusRequest;
import com.budiluhur.petshop.backend.service.GroomingBookingService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/grooming-booking")
public class GroomingBookingController {
    private final GroomingBookingService service;
    private final InternalOrderAccess access;
    public GroomingBookingController(GroomingBookingService service, InternalOrderAccess access) {
        this.service = service; this.access = access;
    }
    @PostMapping("/add")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>> addBooking(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody GroomingBookingRequest request) {
        access.require(key);
        return ok(service.addBooking(request), "Booking dibuat. Selesaikan pembayaran QR untuk mengamankan slot.");
    }
    @GetMapping("/getAll")
    public ResponseEntity<ApiResponse<List<GroomingBookingResponse>>> getAllBookings(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key); return ok(service.getAllBookings(), "Success");
    }
    @GetMapping("/getById/{id}")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>> getBookingById(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @PathVariable("id") Long id) {
        access.require(key); return ok(service.getBookingById(id), "Success");
    }
    @PutMapping("/update/{id}")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>> updateBooking(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @PathVariable("id") Long id, @Valid @RequestBody GroomingBookingRequest request) {
        access.require(key); return ok(service.updateBooking(id, request), "Booking diperbarui.");
    }
    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>> updateBookingStatus(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @PathVariable("id") Long id, @Valid @RequestBody GroomingBookingStatusRequest request) {
        access.require(key); return ok(service.updateBookingStatus(id, request), "Status booking diperbarui.");
    }
    @DeleteMapping("/deleteById/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteBooking(
            @RequestHeader(value = "X-PawCare-Admin-Key", required = false) String key,
            @PathVariable("id") Long id) {
        access.require(key); service.deleteBooking(id); return ok(null, "Booking dihapus dari daftar.");
    }
    @GetMapping("/availableSlots")
    public ResponseEntity<ApiResponse<List<AvailableSlotResponse>>> getAvailableSlots(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ok(service.getAvailableSlots(date), "Success");
    }
    private <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, message), data));
    }
}