package com.budiluhur.petshop.backend.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.config.InternalOrderAccess;
import com.budiluhur.petshop.backend.dto.PosOrderRequest;
import com.budiluhur.petshop.backend.service.OfflineOrderService;
import com.budiluhur.petshop.backend.dto.OrderPaymentReviewRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.dto.SalesOrderStatusRequest;
import com.budiluhur.petshop.backend.service.SalesOrderService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/order")
public class SalesOrderController {
    private final SalesOrderService service;
    private final InternalOrderAccess access;
    private final OfflineOrderService offline;

    public SalesOrderController(SalesOrderService service, InternalOrderAccess access, OfflineOrderService offline) {
        this.service = service;
        this.access = access;
        this.offline = offline;
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> addOrder(
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody SalesOrderRequest request) {
        access.require(key);
        return ok(service.addOrder(request), "Pesanan berhasil dibuat.");
    }

    @PostMapping("/pos")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> pos(
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody PosOrderRequest request) {
        access.require(key);
        return ok(offline.create(request), "Transaksi toko tercatat.");
    }

    @GetMapping("/getAll")
    public ResponseEntity<ApiResponse<List<SalesOrderResponse>>> getAllOrders(
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key);
        return ok(service.getAllOrders(), "Success");
    }

    @GetMapping("/getById/{id}")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> getOrderById(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key);
        return ok(service.getOrderById(id), "Success");
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> updateOrder(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody SalesOrderRequest request) {
        access.require(key);
        return ok(service.updateOrder(id, request), "Pesanan berhasil diperbarui.");
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> updateOrderStatus(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody SalesOrderStatusRequest request) {
        access.require(key);
        return ok(service.updateOrderStatus(id, request), "Status pesanan berhasil diproses.");
    }

    @PutMapping("/{id}/payment")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> reviewPayment(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key,
            @Valid @RequestBody OrderPaymentReviewRequest request) {
        access.require(key);
        return ok(service.reviewPayment(id, request), "Hasil verifikasi pembayaran tersimpan.");
    }

    @DeleteMapping("/deleteById/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteOrder(
            @PathVariable("id") Long id,
            @RequestHeader(name = "X-PawCare-Admin-Key", required = false) String key) {
        access.require(key);
        service.deleteOrder(id);
        return ok(null, "Pesanan berhasil dihapus dari daftar.");
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok(new ApiResponse<>(new Status(200, message), data));
    }
}