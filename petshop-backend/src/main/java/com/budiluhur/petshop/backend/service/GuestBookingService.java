package com.budiluhur.petshop.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.budiluhur.petshop.backend.dto.GroomingBookingRequest;
import com.budiluhur.petshop.backend.dto.GroomingBookingResponse;
import com.budiluhur.petshop.backend.dto.GuestBookingRequest;
import com.budiluhur.petshop.backend.entity.Customer;
import com.budiluhur.petshop.backend.entity.GroomingBooking;
import com.budiluhur.petshop.backend.exception.OrderApiException;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.repository.CustomerRepository;
import com.budiluhur.petshop.backend.repository.GroomingBookingRepository;

@Service
public class GuestBookingService {
    private final CustomerRepository customers;
    private final GroomingBookingRepository bookings;
    private final GroomingBookingService bookingService;

    public GuestBookingService(CustomerRepository customers, GroomingBookingRepository bookings,
            GroomingBookingService bookingService) {
        this.customers = customers;
        this.bookings = bookings;
        this.bookingService = bookingService;
    }

    @Transactional
    public GroomingBookingResponse addGuestBooking(GuestBookingRequest request) {
        if (request == null) throw new ServiceException("Data booking wajib diisi.");
        String name = normalizeName(request.customerName());
        String phone = normalizePhone(request.customerPhone());
        String email = bookingService.normalizeEmail(request.customerEmail(), true);
        String tokenHash = tokenHash(request.bookingToken(), true);
        String fingerprint = fingerprint(request, name, phone, email);

        // Semua reservasi dan pengaturan kalender mengambil mutex yang sama.
        // Retry token yang sama tidak membuat booking atau tagihan kedua.
        bookingService.lockCalendar();
        GroomingBooking existing = bookings.findByPublicTokenHash(tokenHash).orElse(null);
        if (existing != null) {
            requireVisible(existing);
            if (!fingerprint.equals(existing.getRequestFingerprint())) {
                throw new OrderApiException(HttpStatus.CONFLICT,
                    "Token ini sudah digunakan untuk booking lain. Buka booking yang telah tercatat.");
            }
            return bookingService.getBookingById(existing.getId());
        }

        Customer customer = customers.findByPhone(phone).orElse(null);
        if (customer == null) {
            customer = new Customer();
            customer.setName(name);
            customer.setPhone(phone);
            customer.setEmail(email);
            customer.setActive(true);
            customer = customers.saveAndFlush(customer);
        } else if (!Boolean.TRUE.equals(customer.getActive()) || customer.getName() == null
                || !customer.getName().trim().equalsIgnoreCase(name)) {
            throw new ServiceException("Booking belum dapat dibuat dengan data pelanggan tersebut. "
                    + "Periksa nama dan nomor telepon atau hubungi admin.");
        }

        // Email milik pelanggan lama tidak ditimpa dari formulir publik.
        // Email kontak booking ini tersimpan pada snapshot transaksi.
        GroomingBookingRequest bookingRequest = new GroomingBookingRequest(customer.getId(),
            request.serviceId(), request.petName(), request.petType(), request.bookingDate(),
            request.slotCode(), request.notes(), email);
        return bookingService.addGuestReservation(bookingRequest, tokenHash, fingerprint);
    }

    @Transactional
    public GroomingBookingResponse getById(Long id, String token) {
        bookingService.lockCalendar();
        GroomingBooking booking = owned(id, token);
        return bookingService.getBookingById(booking.getId());
    }

    @Transactional
    public GroomingBookingResponse getByToken(String token) {
        bookingService.lockCalendar();
        GroomingBooking booking = owned(null, token);
        return bookingService.getBookingById(booking.getId());
    }

    @Transactional
    public void assertOwned(Long id, String token) {
        if (id == null || id <= 0) throw notFound();
        bookingService.lockCalendar();
        owned(id, token);
    }

    private GroomingBooking owned(Long id, String token) {
        GroomingBooking booking = bookings.findByPublicTokenHash(tokenHash(token, false)).orElseThrow(this::notFound);
        if (id != null && !id.equals(booking.getId())) throw notFound();
        requireVisible(booking);
        return booking;
    }

    private void requireVisible(GroomingBooking booking) {
        if (booking.isDeleted()) throw new OrderApiException(HttpStatus.GONE, "Booking ini sudah dihapus.");
    }

    private OrderApiException notFound() {
        return new OrderApiException(HttpStatus.NOT_FOUND, "Booking tidak ditemukan untuk sesi ini.");
    }

    private String tokenHash(String token, boolean creating) {
        if (token == null || !token.matches("[0-9a-f]{64}")) {
            if (creating) throw new ServiceException("Token booking tidak valid. Muat ulang formulir.");
            throw notFound();
        }
        return sha256(token);
    }

    private String fingerprint(GuestBookingRequest request, String name, String phone, String email) {
        StringBuilder value = new StringBuilder();
        append(value, name.toLowerCase(Locale.ROOT)); append(value, phone); append(value, email);
        append(value, String.valueOf(request.serviceId())); append(value, trim(request.petName()));
        append(value, String.valueOf(request.petType())); append(value, String.valueOf(request.bookingDate()));
        append(value, request.slotCode()); append(value, trim(request.notes()));
        return sha256(value.toString());
    }
    private void append(StringBuilder target, String value) {
        if (value == null) target.append("-1:"); else target.append(value.length()).append(':').append(value);
    }
    private String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException("SHA-256 tidak tersedia.", exception); }
    }
    private String trim(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String normalizeName(String value) {
        if (value == null || value.isBlank() || value.length() > 150) throw new ServiceException("Nama pelanggan wajib diisi, maksimal 150 karakter.");
        return value.trim();
    }
    private String normalizePhone(String value) {
        if (value == null || value.isBlank() || value.length() > 30) throw new ServiceException("Nomor telepon wajib diisi, maksimal 30 karakter.");
        String phone = value.trim();
        if (!phone.matches("[+0-9 ()-]+")) throw new ServiceException("Format nomor telepon tidak valid.");
        phone = phone.replaceAll("[ ()-]", "");
        if (!phone.matches("\\+?[0-9]+")) throw new ServiceException("Format nomor telepon tidak valid.");
        if (phone.startsWith("+")) phone = phone.substring(1);
        else if (phone.startsWith("00")) throw new ServiceException("Gunakan tanda + untuk nomor internasional.");
        else if (phone.startsWith("0")) phone = "62" + phone.substring(1);
        if (phone.startsWith("620") || !phone.matches("[1-9][0-9]{7,14}")) throw new ServiceException("Nomor telepon harus 8–15 digit setelah dirapikan.");
        return phone;
    }
}