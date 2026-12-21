package com.budiluhur.petshop.backend.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.budiluhur.petshop.backend.dto.PaymentResponse;
import com.budiluhur.petshop.backend.dto.PaymentSummaryResponse;
import com.budiluhur.petshop.backend.entity.PaymentTransaction;
import com.budiluhur.petshop.backend.exception.ServiceException;

/** Facade tanpa transaksi luar: setiap target dibayar/kedaluwarsa secara atomik. */
@Service
public class PaymentService {
    private static final Logger LOG = LoggerFactory.getLogger(PaymentService.class);
    private final PaymentLedgerService ledger;
    private final SalesOrderService orders;
    private final GroomingBookingService bookings;
    private final GuestOrderService guests;
    private final GuestBookingService guestBookings;

    public PaymentService(PaymentLedgerService ledger, SalesOrderService orders,
            GroomingBookingService bookings, GuestOrderService guests, GuestBookingService guestBookings) {
        this.ledger = ledger; this.orders = orders; this.bookings = bookings;
        this.guests = guests; this.guestBookings = guestBookings;
    }

    public PaymentResponse get(String type, Long id) {
        return switch (type) {
            case "ORDER" -> orders.paymentForAdmin(id);
            case "BOOKING" -> bookings.paymentForAdmin(id);
            default -> throw new ServiceException("Jenis pembayaran tidak dikenal.");
        };
    }

    public PaymentResponse pay(String type, Long id, String number) {
        return switch (type) {
            case "ORDER" -> orders.payMock(id, number);
            case "BOOKING" -> bookings.payMock(id, number);
            default -> throw new ServiceException("Jenis pembayaran tidak dikenal.");
        };
    }

    public PaymentResponse guestOrder(Long id, String token) {
        guests.assertOwned(id, token); return get("ORDER", id);
    }
    public PaymentResponse payGuestOrder(Long id, String token, String number) {
        guests.assertOwned(id, token); return pay("ORDER", id, number);
    }
    public PaymentResponse guestBooking(Long id, String token) {
        guestBookings.assertOwned(id, token); return get("BOOKING", id);
    }
    public PaymentResponse payGuestBooking(Long id, String token, String number) {
        guestBookings.assertOwned(id, token); return pay("BOOKING", id, number);
    }

    public void expireDue() {
        for (PaymentTransaction payment : ledger.due()) {
            try {
                switch (payment.getSubjectType()) {
                    case "ORDER" -> orders.expirePayment(payment.getSubjectId());
                    case "BOOKING" -> bookings.expirePayment(payment.getSubjectId());
                    default -> throw new ServiceException("Jenis pembayaran tidak dikenal.");
                }
            } catch (RuntimeException failure) {
                LOG.warn("Pembayaran {} belum dapat diproses kedaluwarsanya: {}",
                        payment.getPaymentNumber(), failure.getClass().getSimpleName());
            }
        }
    }
    public List<PaymentResponse> history() { expireDue(); return ledger.history(); }
    public PaymentSummaryResponse summary() { return ledger.summary(); }
}