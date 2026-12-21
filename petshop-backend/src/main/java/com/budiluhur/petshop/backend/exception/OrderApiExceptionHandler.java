package com.budiluhur.petshop.backend.exception;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OrderApiExceptionHandler {

    @ExceptionHandler(OrderApiException.class)
    public ResponseEntity<ApiResponse<Void>> handle(
            OrderApiException ex) {

        return ResponseEntity
            .status(ex.getStatus())
            .body(
                new ApiResponse<>(
                    new Status(
                        ex.getStatus().value(),
                        ex.getMessage()
                    ),
                    null
                )
            );
    }
}