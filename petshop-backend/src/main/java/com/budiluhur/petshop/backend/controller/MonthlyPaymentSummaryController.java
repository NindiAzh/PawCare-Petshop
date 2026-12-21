package com.budiluhur.petshop.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.config.InternalOrderAccess;
import com.budiluhur.petshop.backend.dto.MonthlyPaymentSummaryResponse;
import com.budiluhur.petshop.backend.service.MonthlyPaymentSummaryService;

@RestController
public class MonthlyPaymentSummaryController {

    private final MonthlyPaymentSummaryService service;
    private final InternalOrderAccess access;

    public MonthlyPaymentSummaryController(
            MonthlyPaymentSummaryService service,
            InternalOrderAccess access) {

        this.service = service;
        this.access = access;
    }

    @GetMapping("/api/payment/monthly-summary")
    public ResponseEntity<ApiResponse<MonthlyPaymentSummaryResponse>> summary(
            @RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "month", required = false) Integer month,
            @RequestHeader(
                    name = "X-PawCare-Admin-Key",
                    required = false)
            String key) {

        access.require(key);

        MonthlyPaymentSummaryResponse data =
                service.summary(year, month);

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(200, "Success"),
                        data));
    }
}