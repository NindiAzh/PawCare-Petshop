package com.budiluhur.petshop.backend.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "pawcare.payment-expiry-enabled", havingValue = "true", matchIfMissing = true)
public class PaymentExpiryJob {
    private final PaymentService service;
    public PaymentExpiryJob(PaymentService service) { this.service = service; }
    @Scheduled(fixedDelayString = "${pawcare.payment-sweep-ms:30000}", initialDelay = 5000)
    public void expire() { service.expireDue(); }
}