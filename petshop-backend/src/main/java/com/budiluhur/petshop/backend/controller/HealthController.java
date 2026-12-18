package com.budiluhur.petshop.backend.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public ApiResponse<Map<String, String>> health() {

        return new ApiResponse<>(
            new Status(200, "Success"),
            Map.of(
                "service", "petshop-backend",
                "message", "Backend aktif"
            )
        );
    }
}