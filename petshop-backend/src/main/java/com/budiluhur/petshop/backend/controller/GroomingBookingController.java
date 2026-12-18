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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;
import com.budiluhur.petshop.backend.dto.AvailableSlotResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingRequest;
import com.budiluhur.petshop.backend.dto.GroomingBookingResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingStatusRequest;
import com.budiluhur.petshop.backend.service.GroomingBookingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/grooming-booking")
public class GroomingBookingController {

    private final GroomingBookingService groomingBookingService;

    public GroomingBookingController(
            GroomingBookingService groomingBookingService) {
        this.groomingBookingService = groomingBookingService;
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>> addBooking(
            @Valid @RequestBody GroomingBookingRequest request) {

        GroomingBookingResponse data =
                groomingBookingService.addBooking(request);

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(200, "Booking grooming berhasil dibuat."),
                        data
                )
        );
    }

    @GetMapping("/getAll")
    public ResponseEntity<ApiResponse<List<GroomingBookingResponse>>>
            getAllBookings() {

        List<GroomingBookingResponse> data =
                groomingBookingService.getAllBookings();

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(200, "Success"),
                        data
                )
        );
    }

    @GetMapping("/getById/{id}")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>>
            getBookingById(@PathVariable("id") Long id) {

        GroomingBookingResponse data =
                groomingBookingService.getBookingById(id);

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(200, "Success"),
                        data
                )
        );
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>> updateBooking(
            @PathVariable("id") Long id,
            @Valid @RequestBody GroomingBookingRequest request) {

        GroomingBookingResponse data =
                groomingBookingService.updateBooking(id, request);

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(200, "Booking grooming berhasil diperbarui."),
                        data
                )
        );
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<GroomingBookingResponse>>
            updateBookingStatus(
                    @PathVariable("id") Long id,
                    @Valid @RequestBody GroomingBookingStatusRequest request) {

        GroomingBookingResponse data =
                groomingBookingService.updateBookingStatus(id, request);

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(
                                200,
                                "Status booking grooming berhasil diproses."
                        ),
                        data
                )
        );
    }

    @DeleteMapping("/deleteById/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteBooking(
            @PathVariable("id") Long id) {

        groomingBookingService.deleteBooking(id);

        return ResponseEntity.ok(
                new ApiResponse<Void>(
                        new Status(200, "Booking grooming berhasil dihapus."),
                        null
                )
        );
    }

    @GetMapping("/availableSlots")
    public ResponseEntity<ApiResponse<List<AvailableSlotResponse>>>
            getAvailableSlots(
                    @RequestParam("date")
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate date) {

        List<AvailableSlotResponse> data =
                groomingBookingService.getAvailableSlots(date);

        return ResponseEntity.ok(
                new ApiResponse<>(
                        new Status(200, "Success"),
                        data
                )
        );
    }
}