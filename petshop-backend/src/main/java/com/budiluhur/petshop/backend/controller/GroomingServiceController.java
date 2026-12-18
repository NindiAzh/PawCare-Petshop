package com.budiluhur.petshop.backend.controller;

import java.util.List;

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
import com.budiluhur.petshop.backend.dto.GroomingServiceRequest;
import com.budiluhur.petshop.backend.dto.GroomingServiceResponse;
import com.budiluhur.petshop.backend.service.GroomingServiceService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/grooming-service")
public class GroomingServiceController {

    private final GroomingServiceService groomingServiceService;

    public GroomingServiceController(
            GroomingServiceService groomingServiceService
    ) {
        this.groomingServiceService = groomingServiceService;
    }

    @PostMapping("/add")
    public ApiResponse<GroomingServiceResponse> addService(
            @Valid @RequestBody GroomingServiceRequest request
    ) {
        GroomingServiceResponse service =
                groomingServiceService.addService(request);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Layanan grooming berhasil ditambahkan."
                ),
                service
        );
    }

    @GetMapping("/getAll")
    public ApiResponse<List<GroomingServiceResponse>> getAllServices() {
        List<GroomingServiceResponse> services =
                groomingServiceService.getAllServices();

        return new ApiResponse<>(
                new Status(200, "Success"),
                services
        );
    }

    @GetMapping("/getById/{id}")
    public ApiResponse<GroomingServiceResponse> getServiceById(
            @PathVariable("id") Long id
    ) {
        GroomingServiceResponse service =
                groomingServiceService.getServiceById(id);

        return new ApiResponse<>(
                new Status(200, "Success"),
                service
        );
    }

    @PutMapping("/update/{id}")
    public ApiResponse<GroomingServiceResponse> updateService(
            @PathVariable("id") Long id,
            @Valid @RequestBody GroomingServiceRequest request
    ) {
        GroomingServiceResponse service =
                groomingServiceService.updateService(id, request);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Layanan grooming berhasil diperbarui."
                ),
                service
        );
    }

    @DeleteMapping("/deleteById/{id}")
    public ApiResponse<Void> deleteService(
            @PathVariable("id") Long id
    ) {
        groomingServiceService.deleteService(id);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Layanan grooming berhasil dihapus."
                ),
                null
        );
    }
}