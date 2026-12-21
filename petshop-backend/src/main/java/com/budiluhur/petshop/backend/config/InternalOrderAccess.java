package com.budiluhur.petshop.backend.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.budiluhur.petshop.backend.exception.OrderApiException;

@Component
public class InternalOrderAccess {

    private final String configuredKey;

    public InternalOrderAccess(
            @Value("${pawcare.internal-key:${PAWCARE_INTERNAL_KEY:}}")
            String key) {

        this.configuredKey = key == null ? "" : key;
    }

    public void require(String suppliedKey) {

        if (!configuredKey.matches("[\\x21-\\x7E]{32,256}")) {
            throw new OrderApiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Konfigurasi PAWCARE_INTERNAL_KEY backend belum valid. "
                + "Gunakan 32-256 karakter ASCII tanpa spasi."
            );
        }

        if (suppliedKey == null
                || suppliedKey.length() > 256
                || !MessageDigest.isEqual(
                    configuredKey.getBytes(StandardCharsets.UTF_8),
                    suppliedKey.getBytes(StandardCharsets.UTF_8))) {

            throw new OrderApiException(
                HttpStatus.FORBIDDEN,
                "Akses API admin pesanan ditolak."
            );
        }
    }
}