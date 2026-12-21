package com.budiluhur.petshop.backend.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.dto.GroomingBookingResponse;
import com.budiluhur.petshop.backend.dto.GuestBookingRequest;
import com.budiluhur.petshop.backend.model.BookingStatus;
import com.budiluhur.petshop.backend.model.PaymentStatus;
import com.budiluhur.petshop.backend.model.PetType;
import com.budiluhur.petshop.backend.service.GuestBookingService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/public/grooming-booking")
public class GuestBookingController {
    private final GuestBookingService service;
    public GuestBookingController(GuestBookingService service) { this.service = service; }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<GuestBookingReceipt>> addBooking(@Valid @RequestBody GuestBookingRequest request) {
        return ok(service.addGuestBooking(request), "Booking tercatat. Selesaikan pembayaran sebelum batas waktu untuk mengamankan slot.");
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<GuestBookingReceipt>> getById(@PathVariable("id") Long id,
            @RequestHeader(value = "X-Booking-Token", required = false) String token) {
        return ok(service.getById(id, token), "Success");
    }

    @GetMapping("/by-token")
    public ResponseEntity<ApiResponse<GuestBookingReceipt>> getByToken(
            @RequestHeader(value = "X-Booking-Token", required = false) String token) {
        return ok(service.getByToken(token), "Success");
    }

    private ResponseEntity<ApiResponse<GuestBookingReceipt>> ok(GroomingBookingResponse booking, String message) {
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, message), new GuestBookingReceipt(
            booking.id(), booking.bookingNumber(), booking.serviceName(), booking.petName(), booking.petType(),
            booking.bookingDate(), booking.slotCode(), booking.slotLabel(), booking.price(), booking.status(),
            booking.customerEmail(), booking.paymentStatus(), booking.paymentExpiresAt(), booking.paidAt())));
    }

    public record GuestBookingReceipt(Long id, String bookingNumber, String serviceName, String petName,
            PetType petType, LocalDate bookingDate, String slotCode, String slotLabel, BigDecimal price,
            BookingStatus status, String customerEmail, PaymentStatus paymentStatus,
            OffsetDateTime paymentExpiresAt, OffsetDateTime paidAt) { }
}