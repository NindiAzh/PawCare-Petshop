package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.budiluhur.petshop.backend.dto.PaymentResponse;
import com.budiluhur.petshop.backend.dto.PaymentSummaryResponse;
import com.budiluhur.petshop.backend.entity.PaymentTransaction;
import com.budiluhur.petshop.backend.exception.OrderApiException;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.repository.PaymentTransactionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

/** Domain harus mengunci pesanan/booking SEBELUM memanggil mutasi ledger. */
@Service
public class PaymentLedgerService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal MAX = new BigDecimal("99999999999999999.99");
    private final PaymentTransactionRepository repository;
    private final MockQrRenderer renderer;
    private final Clock clock;
    private final int minutes;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    public PaymentLedgerService(PaymentTransactionRepository repository,
            MockQrRenderer renderer, @Value("${pawcare.payment-minutes:15}") int minutes) {
        this(repository, renderer, minutes, Clock.systemUTC());
    }

    public PaymentLedgerService(PaymentTransactionRepository repository,
            MockQrRenderer renderer, int minutes, Clock clock) {
        if (minutes < 1 || minutes > 60) throw new IllegalArgumentException("Batas pembayaran harus 1-60 menit.");
        this.repository = repository; this.renderer = renderer;
        this.minutes = minutes; this.clock = clock;
    }

    public LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZONE).truncatedTo(ChronoUnit.MICROS);
    }
    public LocalDateTime defaultDeadline() { return now().plusMinutes(minutes); }
    private OffsetDateTime wire(LocalDateTime value) {
        return value == null ? null : value.atZone(ZONE).toOffsetDateTime();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<PaymentTransaction> findLocked(String type, Long id) {
        Optional<PaymentTransaction> result = repository.findForUpdate(type, id);
        result.ifPresent(payment -> entityManager.refresh(payment, LockModeType.PESSIMISTIC_WRITE));
        return result;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentTransaction requireLocked(String type, Long id) {
        return findLocked(type, id).orElseThrow(() -> new OrderApiException(HttpStatus.NOT_FOUND,
                "Pembayaran transaksi ini belum tercatat. Periksa riwayat transaksi lama melalui admin."));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentTransaction createPending(String type, Long id, String number,
            String customerName, BigDecimal amount, String source, LocalDateTime expiresAt) {
        if (repository.findBySubjectTypeAndSubjectId(type, id).isPresent()) {
            throw new ServiceException("Pembayaran transaksi ini sudah dibuat.");
        }
        PaymentTransaction payment = base(type, id, number, customerName, amount, source);
        if (expiresAt == null || !expiresAt.isAfter(now())) {
            throw new ServiceException("Waktu pembayaran harus berakhir setelah waktu sekarang.");
        }
        payment.setMethod("QRIS_MOCK"); payment.setStatus("PENDING"); payment.setExpiresAt(expiresAt);
        return repository.saveAndFlush(payment);
    }

    private PaymentTransaction base(String type, Long id, String number,
            String customerName, BigDecimal amount, String source) {
        if (!Set.of("ORDER", "BOOKING").contains(type) || id == null || id <= 0
                || !Set.of("ONLINE", "OFFLINE", "LEGACY").contains(source)) {
            throw new ServiceException("Jenis atau sumber transaksi pembayaran tidak valid.");
        }
        PaymentTransaction payment = new PaymentTransaction();
        payment.setPaymentNumber(newNumber()); payment.setSubjectType(type); payment.setSubjectId(id);
        payment.setSubjectNumber(number); payment.setCustomerName(customerName);
        payment.setAmount(money(amount, false)); payment.setSource(source); payment.setCreatedAt(now());
        return payment;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void updatePending(PaymentTransaction payment, BigDecimal amount, String customerName) {
        if (!"PENDING".equals(payment.getStatus())) throw new ServiceException("Pembayaran tidak dapat diubah.");
        if (isDue(payment)) throw new ServiceException("Batas pembayaran sudah berakhir. Muat ulang transaksi.");
        BigDecimal normalized = money(amount, false);
        if (normalized.compareTo(payment.getAmount()) != 0) {
            payment.setAmount(normalized); payment.setPaymentNumber(newNumber());
        }
        payment.setCustomerName(customerName);
    }

    public boolean isDue(PaymentTransaction payment) {
        return "PENDING".equals(payment.getStatus()) && payment.getExpiresAt() != null
                && !now().isBefore(payment.getExpiresAt());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void shortenDeadline(PaymentTransaction payment, LocalDateTime deadline) {
        if (!"PENDING".equals(payment.getStatus())) {
            throw new ServiceException("Batas pembayaran yang sudah berakhir tidak dapat diubah.");
        }
        if (deadline == null) throw new ServiceException("Batas pembayaran wajib diisi.");
        if (payment.getExpiresAt() == null || deadline.isBefore(payment.getExpiresAt())) {
            payment.setExpiresAt(deadline);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markPaid(PaymentTransaction payment, String expectedNumber) {
        if (expectedNumber == null || !expectedNumber.equals(payment.getPaymentNumber())) {
            throw new OrderApiException(HttpStatus.CONFLICT, "QR pembayaran sudah berubah. Muat ulang halaman pembayaran.");
        }
        if (!"QRIS_MOCK".equals(payment.getMethod())) throw new ServiceException("Pembayaran ini tidak memakai QRIS.");
        if ("PAID".equals(payment.getStatus())) return true;
        if (!"PENDING".equals(payment.getStatus())) return false;
        LocalDateTime acceptedAt = now();
        if (payment.getExpiresAt() == null || !acceptedAt.isBefore(payment.getExpiresAt())) return false;
        payment.setStatus("PAID"); payment.setPaidAt(acceptedAt);
        return true;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void markExpired(PaymentTransaction payment) {
        if ("PENDING".equals(payment.getStatus())) payment.setStatus("EXPIRED");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void markCancelled(PaymentTransaction payment) {
        if ("PAID".equals(payment.getStatus())) throw new ServiceException("Pembayaran lunas membutuhkan alur pengembalian dana.");
        if ("PENDING".equals(payment.getStatus())) payment.setStatus("CANCELLED");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentTransaction recordCash(String type, Long id, String number, String name,
            BigDecimal amount, BigDecimal tendered) {
        BigDecimal total = money(amount, false), cash = money(tendered, true);
        if (cash.compareTo(total) < 0) throw new ServiceException("Uang diterima kurang dari total transaksi.");
        if (repository.findBySubjectTypeAndSubjectId(type, id).isPresent()) {
            throw new ServiceException("Transaksi ini sudah memiliki pembayaran.");
        }
        PaymentTransaction payment = base(type, id, number, name, total, "OFFLINE");
        payment.setMethod("CASH"); payment.setStatus("PAID"); payment.setPaidAt(now());
        payment.setCashReceived(cash); payment.setCashChange(cash.subtract(total));
        return repository.saveAndFlush(payment);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentTransaction recordLegacyPaid(String type, Long id, String number, String name,
            BigDecimal amount, LocalDateTime paidAt) {
        PaymentTransaction existing = findLocked(type, id).orElse(null);
        if (existing != null) return existing;
        PaymentTransaction payment = base(type, id, number, name, amount, "LEGACY");
        payment.setMethod("LEGACY_MANUAL"); payment.setStatus("PAID"); payment.setPaidAt(paidAt);
        return repository.saveAndFlush(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransaction> due() {
        return repository.findDue(now(), PageRequest.of(0, 200));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> history() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(payment -> response(payment, false)).toList();
    }

    @Transactional(readOnly = true)
    public PaymentSummaryResponse summary() {
        BigDecimal total = ZERO, products = ZERO, grooming = ZERO, qris = ZERO,
                cash = ZERO, legacy = ZERO, online = ZERO, offline = ZERO, today = ZERO;
        long count = 0, todayCount = 0;
        LocalDate date = now().toLocalDate();
        for (PaymentTransaction p : repository.findByStatus("PAID")) {
            BigDecimal amount = p.getAmount(); total = total.add(amount); count++;
            if ("ORDER".equals(p.getSubjectType())) products = products.add(amount);
            if ("BOOKING".equals(p.getSubjectType())) grooming = grooming.add(amount);
            if ("QRIS_MOCK".equals(p.getMethod())) qris = qris.add(amount);
            if ("CASH".equals(p.getMethod())) cash = cash.add(amount);
            if ("LEGACY_MANUAL".equals(p.getMethod())) legacy = legacy.add(amount);
            if ("ONLINE".equals(p.getSource())) online = online.add(amount);
            if ("OFFLINE".equals(p.getSource())) offline = offline.add(amount);
            if (p.getPaidAt() != null && p.getPaidAt().toLocalDate().equals(date)) {
                today = today.add(amount); todayCount++;
            }
        }
        return new PaymentSummaryResponse(total, products, grooming, qris, cash, legacy,
                online, offline, today, count, todayCount, wire(now()));
    }

    public PaymentResponse response(PaymentTransaction p, boolean includeQr) {
        String image = includeQr && "QRIS_MOCK".equals(p.getMethod())
                && "PENDING".equals(p.getStatus()) && !isDue(p)
                ? renderer.render(p.getPaymentNumber(), p.getAmount()) : null;
        return new PaymentResponse(p.getId(), p.getPaymentNumber(), p.getSubjectType(),
                p.getSubjectId(), p.getSubjectNumber(), p.getCustomerName(), p.getAmount(),
                p.getStatus(), p.getMethod(), p.getSource(), wire(p.getCreatedAt()),
                wire(p.getExpiresAt()), wire(p.getPaidAt()), wire(now()), image,
                p.getCashReceived(), p.getCashChange());
    }

    private String newNumber() { return "PAY-" + UUID.randomUUID().toString().replace("-", ""); }
    private BigDecimal money(BigDecimal value, boolean allowZero) {
        if (value == null || value.signum() < 0 || (!allowZero && value.signum() == 0)
                || value.compareTo(MAX) > 0) throw new ServiceException("Nilai pembayaran tidak valid.");
        try { return value.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException ex) { throw new ServiceException("Nilai pembayaran maksimal dua angka desimal."); }
    }
}