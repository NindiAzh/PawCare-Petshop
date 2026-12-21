package com.budiluhur.petshop.backend.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Base64;
import java.util.Map;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

/** QR lokal untuk simulasi. Payload bukan format QRIS pembayaran bank. */
@Component
public class MockQrRenderer {

    public String render(String paymentNumber, BigDecimal amount) {
        if (paymentNumber == null || paymentNumber.isBlank()
                || paymentNumber.length() > 80
                || !paymentNumber.matches("[A-Za-z0-9-]+")
                || amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Data QR pembayaran tidak valid.");
        }

        String payload = "PAWCARE-MOCK-QRIS|" + paymentNumber + "|IDR|"
                + amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();

        try {
            BitMatrix matrix = new QRCodeWriter().encode(
                    payload, BarcodeFormat.QR_CODE, 320, 320,
                    Map.of(
                        EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                        EncodeHintType.MARGIN, 4,
                        EncodeHintType.CHARACTER_SET, "UTF-8"
                    ));

            BufferedImage image = new BufferedImage(
                    matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x102D29 : 0xFFFFFF);
                }
            }

            try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                if (!ImageIO.write(image, "png", output)) {
                    throw new IOException("Penulis PNG tidak tersedia.");
                }
                return "data:image/png;base64,"
                        + Base64.getEncoder().encodeToString(output.toByteArray());
            }
        } catch (WriterException | IOException ex) {
            throw new IllegalStateException("QR pembayaran belum dapat dibuat.", ex);
        }
    }
}