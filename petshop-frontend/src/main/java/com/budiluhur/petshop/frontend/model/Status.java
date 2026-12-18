package com.budiluhur.petshop.frontend.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Status(
        Integer responseCode,
        String responseMessage
) {
}