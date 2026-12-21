package com.budiluhur.petshop.frontend.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.validation.BindingResult;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.budiluhur.petshop.frontend.model.ApiResponse;

final class OrderUiErrors {

    private OrderUiErrors() {
    }

    static Map<String, String> fields(BindingResult errors) {
        Map<String, String> result = new LinkedHashMap<>();

        errors.getFieldErrors().forEach(error ->
            result.putIfAbsent(
                error.getField(),
                error.isBindingFailure()
                    ? "Isikan angka atau pilihan yang valid."
                    : error.getDefaultMessage()
            )
        );

        return result;
    }

    static boolean rejected(RestClientException exception) {
        return exception instanceof RestClientResponseException response
            && Set.of(400, 401, 403, 404, 409, 410, 422)
                .contains(response.getStatusCode().value());
    }

    static int readStatus(RestClientException exception) {
        return rejected(exception)
            ? ((RestClientResponseException) exception)
                .getStatusCode().value()
            : 502;
    }

    static String message(RestClientException exception) {
        if ("Atur PAWCARE_INTERNAL_KEY yang sama pada backend dan frontend."
                .equals(exception.getMessage())) {
            return exception.getMessage();
        }

        if (rejected(exception)) {
            try {
                RestClientResponseException response =
                    (RestClientResponseException) exception;

                ApiResponse<Object> body = response.getResponseBodyAs(
                    new ParameterizedTypeReference<ApiResponse<Object>>() {
                    }
                );

                if (body != null
                        && body.status() != null
                        && Integer.valueOf(response.getStatusCode().value())
                            .equals(body.status().responseCode())
                        && body.status().responseMessage() != null
                        && !body.status().responseMessage().isBlank()
                        && body.status().responseMessage().length() <= 500) {

                    return body.status().responseMessage();
                }
            } catch (RuntimeException ignored) {
            }

            return "Permintaan ditolak. Periksa data dan status pesanan.";
        }

        return "Hasil permintaan belum dapat dipastikan. "
            + "Periksa pesanan sebelum mencoba lagi.";
    }
}