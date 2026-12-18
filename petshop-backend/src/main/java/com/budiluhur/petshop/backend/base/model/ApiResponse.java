package com.budiluhur.petshop.backend.base.model;

public record ApiResponse<T>(
        Status status,
        T data) {
}