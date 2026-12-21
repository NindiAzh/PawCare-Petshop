package com.budiluhur.petshop.backend.exception;

import org.springframework.http.HttpStatus;

public class OrderApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final HttpStatus status;

    public OrderApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}