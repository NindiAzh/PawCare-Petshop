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
import com.budiluhur.petshop.backend.dto.CustomerRequest;
import com.budiluhur.petshop.backend.dto.CustomerResponse;
import com.budiluhur.petshop.backend.service.CustomerService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customer")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping("/add")
    public ApiResponse<CustomerResponse> addCustomer(
            @Valid @RequestBody CustomerRequest request
    ) {
        CustomerResponse customer =
                customerService.addCustomer(request);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Pelanggan berhasil ditambahkan."
                ),
                customer
        );
    }

    @GetMapping("/getAll")
    public ApiResponse<List<CustomerResponse>> getAllCustomers() {
        List<CustomerResponse> customers =
                customerService.getAllCustomers();

        return new ApiResponse<>(
                new Status(200, "Success"),
                customers
        );
    }

    @GetMapping("/getById/{id}")
    public ApiResponse<CustomerResponse> getCustomerById(
            @PathVariable("id") Long id
    ) {
        CustomerResponse customer =
                customerService.getCustomerById(id);

        return new ApiResponse<>(
                new Status(200, "Success"),
                customer
        );
    }

    @PutMapping("/update/{id}")
    public ApiResponse<CustomerResponse> updateCustomer(
            @PathVariable("id") Long id,
            @Valid @RequestBody CustomerRequest request
    ) {
        CustomerResponse customer =
                customerService.updateCustomer(id, request);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Pelanggan berhasil diperbarui."
                ),
                customer
        );
    }

    @DeleteMapping("/deleteById/{id}")
    public ApiResponse<Void> deleteCustomer(
            @PathVariable("id") Long id
    ) {
        customerService.deleteCustomer(id);

        return new ApiResponse<>(
                new Status(
                        200,
                        "Pelanggan berhasil dihapus."
                ),
                null
        );
    }
}