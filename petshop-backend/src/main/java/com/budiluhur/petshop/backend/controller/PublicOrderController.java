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
import com.budiluhur.petshop.backend.dto.CheckoutOptionsResponse;
import com.budiluhur.petshop.backend.dto.GuestOrderRequest;
import com.budiluhur.petshop.backend.dto.OrderPaymentConfirmationRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.service.GuestOrderService;
import com.budiluhur.petshop.backend.service.OrderPolicy;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/public/order")
public class PublicOrderController {
    private final GuestOrderService service;
    private final OrderPolicy policy;

    public PublicOrderController(GuestOrderService service, OrderPolicy policy) {
        this.service = service;
        this.policy = policy;
    }

    @GetMapping("/options")
    public ResponseEntity<ApiResponse<CheckoutOptionsResponse>> options() {
        return ok(policy.options(), "Success");
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> add(
            @Valid @RequestBody GuestOrderRequest request) {
        return ok(service.addGuestOrder(request), "Pesanan tercatat. Pembayaran belum dinyatakan lunas.");
    }

    @GetMapping("/by-token")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> byToken(
            @RequestHeader(name = "X-Order-Token", required = false) String token) {
        return ok(service.getByToken(token), "Success");
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> detail(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-Order-Token", required = false) String token) {
        return ok(service.getById(id, token), "Success");
    }

    @PostMapping("/{id}/payment-confirmation")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> confirm(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-Order-Token", required = false) String token,
            @Valid @RequestBody OrderPaymentConfirmationRequest request) {
        return ok(service.confirmPayment(id, token, request.paymentReference()),
                "Konfirmasi diterima dan menunggu pemeriksaan admin.");
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, message), data));
    }
}