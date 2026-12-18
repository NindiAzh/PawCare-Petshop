package com.budiluhur.petshop.backend.exception;

import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.budiluhur.petshop.backend.base.model.ApiResponse;
import com.budiluhur.petshop.backend.base.model.Status;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<ApiResponse<Void>> handleService(
            ServiceException ex) {

        return buildError(
                HttpStatus.BAD_REQUEST,
                ex.getMessage()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(
            MethodArgumentNotValidException ex) {

        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField()
                        + ": "
                        + error.getDefaultMessage())
                .distinct()
                .sorted()
                .collect(Collectors.joining(" "));

        if (message.isBlank()) {
            message = "Data yang dikirim tidak valid.";
        }

        return buildError(
                HttpStatus.BAD_REQUEST,
                message
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableJson(
            HttpMessageNotReadableException ex) {

        return buildError(
                HttpStatus.BAD_REQUEST,
                "Format JSON atau tipe data tidak sesuai. "
                        + "Periksa kembali data yang dikirim."
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex) {

        return buildError(
                HttpStatus.BAD_REQUEST,
                "Parameter '" + ex.getName()
                        + "' memiliki tipe data yang tidak sesuai."
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrity(
            DataIntegrityViolationException ex) {

        return buildError(
                HttpStatus.BAD_REQUEST,
                "Data melanggar aturan database. "
                        + "Periksa nilai yang harus unik "
                        + "dan hubungan antardata."
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(
            Exception ex) {

        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();

            String message = switch (status.value()) {
                case 400 -> "Permintaan tidak valid.";
                case 404 -> "Endpoint tidak ditemukan.";
                case 405 -> "Metode HTTP tidak didukung "
                        + "untuk endpoint ini.";
                case 415 -> "Content-Type tidak didukung. "
                        + "Gunakan application/json.";
                default -> "Permintaan HTTP tidak dapat diproses.";
            };

            if (status.is5xxServerError()) {
                log.error("Kesalahan saat memproses request.", ex);
                message = "Terjadi kesalahan pada server.";
            }

            ApiResponse<Void> body = new ApiResponse<>(
                    new Status(status.value(), message),
                    null
            );

            return ResponseEntity.status(status)
                    .headers(errorResponse.getHeaders())
                    .body(body);
        }

        log.error("Kesalahan server yang tidak terduga.", ex);

        return buildError(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Terjadi kesalahan pada server."
        );
    }

    private ResponseEntity<ApiResponse<Void>> buildError(
            HttpStatusCode status,
            String message) {

        ApiResponse<Void> body = new ApiResponse<>(
                new Status(status.value(), message),
                null
        );

        return ResponseEntity.status(status).body(body);
    }
}