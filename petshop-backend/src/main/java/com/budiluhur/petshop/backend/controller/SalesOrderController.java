package com.budiluhur.petshop.backend.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.dto.SalesOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.dto.SalesOrderStatusRequest;
import com.budiluhur.petshop.backend.service.SalesOrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/order")
public class SalesOrderController {

    private final SalesOrderService salesOrderService;

    public SalesOrderController(
            SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> addOrder(
            @Valid @RequestBody SalesOrderRequest request) {

        SalesOrderResponse data =
                salesOrderService.addOrder(request);

        return ResponseEntity.ok(
            new ApiResponse<>(
                new Status(
                    200,
                    "Pesanan berhasil dibuat."
                ),
                data
            )
        );
    }

    @GetMapping("/getAll")
    public ResponseEntity<ApiResponse<List<SalesOrderResponse>>>
            getAllOrders() {

        List<SalesOrderResponse> data =
                salesOrderService.getAllOrders();

        return ResponseEntity.ok(
            new ApiResponse<>(
                new Status(200, "Success"),
                data
            )
        );
    }

    @GetMapping("/getById/{id}")
    public ResponseEntity<ApiResponse<SalesOrderResponse>>
            getOrderById(
                @PathVariable("id") Long id) {

        SalesOrderResponse data =
                salesOrderService.getOrderById(id);

        return ResponseEntity.ok(
            new ApiResponse<>(
                new Status(200, "Success"),
                data
            )
        );
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> updateOrder(
            @PathVariable("id") Long id,
            @Valid @RequestBody SalesOrderRequest request) {

        SalesOrderResponse data = salesOrderService.updateOrder(id, request);

        return ResponseEntity.ok(
            new ApiResponse<>(
                new Status(200, "Pesanan berhasil diperbarui."),
                data
            )
        );
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SalesOrderResponse>>
            updateOrderStatus(
                @PathVariable("id") Long id,
                @Valid @RequestBody SalesOrderStatusRequest request) {

        SalesOrderResponse data =
                salesOrderService.updateOrderStatus(
                    id,
                    request
                );

        return ResponseEntity.ok(
            new ApiResponse<>(
                new Status(
                    200,
                    "Status pesanan berhasil diproses."
                ),
                data
            )
        );
    }

    @DeleteMapping("/deleteById/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteOrder(
            @PathVariable("id") Long id) {

        salesOrderService.deleteOrder(id);

        return ResponseEntity.ok(
            new ApiResponse<Void>(
                new Status(200, "Pesanan berhasil dihapus."),
                null
            )
        );
    }
}

