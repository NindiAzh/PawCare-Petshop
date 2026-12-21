package com.budiluhur.petshop.backend.controller;

import java.util.List;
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
import com.budiluhur.petshop.backend.config.InternalOrderAccess;
import com.budiluhur.petshop.backend.dto.PaymentPayRequest;
import com.budiluhur.petshop.backend.dto.PaymentResponse;
import com.budiluhur.petshop.backend.dto.PaymentSummaryResponse;
import com.budiluhur.petshop.backend.service.PaymentService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {
    private final PaymentService service;
    private final InternalOrderAccess access;
    public PaymentController(PaymentService service, InternalOrderAccess access) {
        this.service = service; this.access = access;
    }
    @GetMapping("/getAll")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> history(
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key); return ok(service.history());
    }
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<PaymentSummaryResponse>> summary(
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key); return ok(service.summary());
    }
    @GetMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<PaymentResponse>> get(@PathVariable("type") String type,
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key); return ok(service.get(type, id));
    }
    @PostMapping("/{type}/{id}/pay")
    public ResponseEntity<ApiResponse<PaymentResponse>> pay(@PathVariable("type") String type,
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody PaymentPayRequest request) {
        access.require(key); return ok(service.pay(type, id, request.paymentNumber()));
    }
    private <T> ResponseEntity<ApiResponse<T>> ok(T data) {
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, "Success"), data));
    }
}