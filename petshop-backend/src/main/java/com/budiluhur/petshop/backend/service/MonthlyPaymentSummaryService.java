package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.budiluhur.petshop.backend.dto.MonthlyPaymentSummaryResponse;
import com.budiluhur.petshop.backend.exception.OrderApiException;
import com.budiluhur.petshop.backend.repository.PaymentTransactionRepository;

@Service
@Transactional(readOnly = true)
public class MonthlyPaymentSummaryService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final PaymentTransactionRepository repository;
    private final PaymentLedgerService ledger;

    public MonthlyPaymentSummaryService(
            PaymentTransactionRepository repository,
            PaymentLedgerService ledger) {

        this.repository = repository;
        this.ledger = ledger;
    }

    public MonthlyPaymentSummaryResponse summary(
            Integer requestedYear,
            Integer requestedMonth) {

        // ledger.now() menggunakan waktu Asia/Jakarta.
        YearMonth current = YearMonth.from(ledger.now());

        int year = requestedYear == null
                ? current.getYear()
                : requestedYear;

        int month = requestedMonth == null
                ? current.getMonthValue()
                : requestedMonth;

        if (year < 1000 || year > 9998) {
            throw new OrderApiException(
                    HttpStatus.BAD_REQUEST,
                    "Tahun laporan harus antara 1000 dan 9998.");
        }

        if (month < 1 || month > 12) {
            throw new OrderApiException(
                    HttpStatus.BAD_REQUEST,
                    "Bulan laporan harus antara 1 dan 12.");
        }

        YearMonth period = YearMonth.of(year, month);

        LocalDateTime start = period.atDay(1).atStartOfDay();

        LocalDateTime end = period.plusMonths(1)
                .atDay(1)
                .atStartOfDay();

        BigDecimal qris = ZERO;
        BigDecimal cash = ZERO;
        BigDecimal total = ZERO;
        BigDecimal other = ZERO;

        for (PaymentTransactionRepository.MonthlyMethodTotal row
                : repository.summarizePaidMonth(start, end)) {

            BigDecimal amount = row.getAmount();
            total = total.add(amount);

            if ("QRIS_MOCK".equals(row.getMethod())) {
                qris = qris.add(amount);

            } else if ("CASH".equals(row.getMethod())) {
                cash = cash.add(amount);

            } else {
                // Pembayaran lama tetap masuk total.
                other = other.add(amount);
            }
        }

        int firstPaymentYear = repository.findEarliestPaidAt()
                .map(LocalDateTime::getYear)
                .orElse(current.getYear());

        return new MonthlyPaymentSummaryResponse(
                year,
                month,
                qris,
                cash,
                total,
                other,
                firstPaymentYear);
    }
}