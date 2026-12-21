package com.budiluhur.petshop.backend.controller;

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
import com.budiluhur.petshop.backend.dto.PaymentPayRequest;
import com.budiluhur.petshop.backend.dto.PaymentResponse;
import com.budiluhur.petshop.backend.service.PaymentService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/public")
public class PublicPaymentController {
    private final PaymentService service;
    public PublicPaymentController(PaymentService service) { this.service = service; }
    @GetMapping("/order/{id}/payment")
    public ResponseEntity<ApiResponse<PaymentResponse>> order(@PathVariable("id") Long id,
            @RequestHeader(name = "X-Order-Token", required = false) String token) {
        return ok(service.guestOrder(id, token));
    }
    @PostMapping("/order/{id}/payment/pay")
    public ResponseEntity<ApiResponse<PaymentResponse>> payOrder(@PathVariable("id") Long id,
            @RequestHeader(name = "X-Order-Token", required = false) String token,
            @Valid @RequestBody PaymentPayRequest request) {
        return ok(service.payGuestOrder(id, token, request.paymentNumber()));
    }
    @GetMapping("/grooming-booking/{id}/payment")
    public ResponseEntity<ApiResponse<PaymentResponse>> booking(@PathVariable("id") Long id,
            @RequestHeader(name = "X-Booking-Token", required = false) String token) {
        return ok(service.guestBooking(id, token));
    }
    @PostMapping("/grooming-booking/{id}/payment/pay")
    public ResponseEntity<ApiResponse<PaymentResponse>> payBooking(@PathVariable("id") Long id,
            @RequestHeader(name = "X-Booking-Token", required = false) String token,
            @Valid @RequestBody PaymentPayRequest request) {
        return ok(service.payGuestBooking(id, token, request.paymentNumber()));
    }
    private ResponseEntity<ApiResponse<PaymentResponse>> ok(PaymentResponse data) {
        String message = "EXPIRED".equals(data.status()) ? "Batas waktu pembayaran sudah berakhir."
                : "PAID".equals(data.status()) ? "Pembayaran tercatat." : "Success";
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, message), data));
    }
}