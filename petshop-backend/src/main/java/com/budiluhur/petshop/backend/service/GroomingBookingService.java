package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.budiluhur.petshop.backend.dto.AvailableSlotResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingRequest;
import com.budiluhur.petshop.backend.dto.GroomingBookingResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingStatusRequest;
import com.budiluhur.petshop.backend.dto.GroomingScheduleRequest;
import com.budiluhur.petshop.backend.dto.PaymentResponse;
import com.budiluhur.petshop.backend.entity.Customer;
import com.budiluhur.petshop.backend.entity.GroomingBooking;
import com.budiluhur.petshop.backend.entity.GroomingScheduleBlock;
import com.budiluhur.petshop.backend.entity.GroomingServiceEntity;
import com.budiluhur.petshop.backend.entity.PaymentTransaction;
import com.budiluhur.petshop.backend.exception.OrderApiException;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.model.BookingStatus;
import com.budiluhur.petshop.backend.model.GroomingSlot;
import com.budiluhur.petshop.backend.model.PaymentStatus;
import com.budiluhur.petshop.backend.model.PetType;
import com.budiluhur.petshop.backend.repository.CustomerRepository;
import com.budiluhur.petshop.backend.repository.GroomingBookingRepository;
import com.budiluhur.petshop.backend.repository.GroomingCalendarMutexRepository;
import com.budiluhur.petshop.backend.repository.GroomingScheduleBlockRepository;
import com.budiluhur.petshop.backend.repository.GroomingServiceRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

@Service
@Transactional(readOnly = true)
public class GroomingBookingService {
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999999.99");
    private final GroomingBookingRepository bookings;
    private final CustomerRepository customers;
    private final GroomingServiceRepository services;
    private final GroomingCalendarMutexRepository calendar;
    private final GroomingScheduleBlockRepository blocks;
    private final PaymentLedgerService ledger;
    @PersistenceContext
    private EntityManager entityManager;

    public GroomingBookingService(GroomingBookingRepository bookings, CustomerRepository customers,
            GroomingServiceRepository services, GroomingCalendarMutexRepository calendar,
            GroomingScheduleBlockRepository blocks, PaymentLedgerService ledger) {
        this.bookings = bookings; this.customers = customers; this.services = services;
        this.calendar = calendar; this.blocks = blocks; this.ledger = ledger;
    }

    // Urutan kunci seluruh operasi: mutex kalender -> booking -> ledger.
    // Mutex merupakan row database sehingga juga bekerja pada dua proses server.
    @Transactional
    public void lockCalendar() {
        calendar.lockCalendar().orElseThrow(() -> new ServiceException(
                "Kalender belum diinisialisasi. Jalankan migrasi database PawCare V2."));
    }

    @Transactional
    public List<GroomingBookingResponse> getAllBookings() {
        lockCalendar();
        expireDueLocked();
        return bookings.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
            .filter(booking -> !booking.isDeleted()).map(GroomingBookingResponse::from).toList();
    }

    @Transactional
    public GroomingBookingResponse getBookingById(Long id) {
        lockCalendar();
        GroomingBooking booking = findForUpdate(id);
        expireIfDueLocked(booking);
        return GroomingBookingResponse.from(booking);
    }

    @Transactional
    public List<AvailableSlotResponse> getAvailableSlots(LocalDate date) {
        validateDate(date);
        if (date.isBefore(ledger.now().toLocalDate())) throw new ServiceException("Pilih tanggal mulai hari ini.");
        lockCalendar();
        expireDueLocked();
        return availableSlotsLocked(date);
    }

    @Transactional
    public List<AvailableSlotResponse> changeSchedule(GroomingScheduleRequest request) {
        if (request == null || request.closed() == null) throw new ServiceException("Status jadwal wajib diisi.");
        validateDate(request.date());
        GroomingSlot slot = slot(request.slotCode());
        if (request.date().isBefore(ledger.now().toLocalDate())) throw new ServiceException("Jadwal lampau tidak dapat diubah.");
        lockCalendar();
        expireDueLocked();
        GroomingScheduleBlock existing = blocks.findByScheduleDateAndSlotCode(request.date(), slot.getCode()).orElse(null);
        if (request.closed()) {
            if (bookings.existsByActiveSlotKey(key(request.date(), slot))) {
                throw new ServiceException("Jam tersebut sedang ditahan atau sudah dipesan. Jadwal tidak ditutup.");
            }
            if (existing == null) {
                GroomingScheduleBlock block = new GroomingScheduleBlock();
                block.setScheduleDate(request.date()); block.setSlotCode(slot.getCode());
                blocks.saveAndFlush(block);
            }
        } else if (existing != null) {
            blocks.delete(existing); blocks.flush();
        }
        return availableSlotsLocked(request.date());
    }

    private List<AvailableSlotResponse> availableSlotsLocked(LocalDate date) {
        Map<String, GroomingBooking> occupied = new HashMap<>();
        bookings.findByBookingDateAndActiveSlotKeyIsNotNull(date)
            .forEach(booking -> occupied.put(booking.getSlotCode(), booking));
        Set<String> closed = new HashSet<>();
        blocks.findByScheduleDate(date).forEach(block -> closed.add(block.getSlotCode()));
        LocalDateTime now = ledger.now();
        List<AvailableSlotResponse> result = new ArrayList<>();
        for (GroomingSlot slot : GroomingSlot.values()) {
            boolean isClosed = closed.contains(slot.getCode());
            GroomingBooking booking = occupied.get(slot.getCode());
            String reason;
            if (!date.atTime(slot.getStartTime()).isAfter(now)) reason = "PAST";
            else if (isClosed) reason = "CLOSED";
            else if (booking != null) reason = booking.getPaymentStatus() == PaymentStatus.UNPAID
                    && booking.getStatus() == BookingStatus.PENDING ? "HELD" : "BOOKED";
            else reason = "AVAILABLE";
            result.add(new AvailableSlotResponse(slot.getCode(), slot.getLabel(),
                "AVAILABLE".equals(reason), reason, isClosed));
        }
        return result;
    }

    @Transactional
    public GroomingBookingResponse addBooking(GroomingBookingRequest request) {
        return createBooking(request, "OFFLINE", null, null);
    }

    @Transactional
    public GroomingBookingResponse addGuestReservation(GroomingBookingRequest request, String tokenHash, String fingerprint) {
        if (tokenHash == null || !tokenHash.matches("[0-9a-f]{64}")
                || fingerprint == null || !fingerprint.matches("[0-9a-f]{64}")) {
            throw new ServiceException("Identitas reservasi tidak valid.");
        }
        return createBooking(request, "ONLINE", tokenHash, fingerprint);
    }

    private GroomingBookingResponse createBooking(GroomingBookingRequest request, String source,
            String tokenHash, String fingerprint) {
        GroomingSlot slot = validateRequest(request);
        lockCalendar();
        expireDueLocked();
        Customer customer = activeCustomer(request.customerId());
        GroomingServiceEntity service = activeService(request.serviceId());
        validatePet(service, request.petType());
        BigDecimal price = validatePrice(service.getPrice());
        String email = normalizeEmail(trim(request.customerEmail()) == null ? customer.getEmail() : request.customerEmail(), false);
        ensureSlotAvailable(request.bookingDate(), slot, null);
        requireFuture(request.bookingDate(), slot);

        LocalDateTime deadline = ledger.defaultDeadline();
        LocalDateTime slotStart = request.bookingDate().atTime(slot.getStartTime());
        if (slotStart.isBefore(deadline)) deadline = slotStart;
        if (!deadline.isAfter(ledger.now())) throw new ServiceException("Jam grooming sudah dimulai. Pilih jam lain.");

        GroomingBooking booking = new GroomingBooking();
        booking.setBookingNumber("GRM-" + UUID.randomUUID().toString().replace("-", ""));
        booking.setCustomer(customer); booking.setCustomerNameSnapshot(customer.getName());
        booking.setCustomerPhoneSnapshot(customer.getPhone()); booking.setCustomerEmailSnapshot(email);
        booking.setGroomingService(service); booking.setServiceNameSnapshot(service.getName());
        booking.setPrice(price); booking.setPetName(request.petName().trim()); booking.setPetType(request.petType());
        booking.setBookingDate(request.bookingDate()); booking.setSlotCode(slot.getCode());
        booking.setStatus(BookingStatus.PENDING); booking.setPaymentStatus(PaymentStatus.UNPAID);
        booking.setPaymentExpiresAt(deadline); booking.setNotes(trim(request.notes()));
        booking.setPublicTokenHash(tokenHash); booking.setRequestFingerprint(fingerprint);
        save(booking);
        ledger.createPending("BOOKING", booking.getId(), booking.getBookingNumber(),
                booking.getCustomerNameSnapshot(), booking.getPrice(), source, deadline);
        return GroomingBookingResponse.from(booking);
    }

    @Transactional(noRollbackFor = BookingExpiredException.class)
    public GroomingBookingResponse updateBooking(Long id, GroomingBookingRequest request) {
        GroomingSlot slot = validateRequest(request);
        lockCalendar();
        GroomingBooking booking = findForUpdate(id);
        if (expireIfDueLocked(booking)) throw new BookingExpiredException();
        PaymentTransaction payment = ledger.findLocked("BOOKING", id).orElse(null);
        requireUnpaid(booking, payment);
        if (booking.getStatus() != BookingStatus.PENDING) throw new ServiceException("Hanya booking PENDING yang dapat diubah.");
        if (payment != null && !"PENDING".equals(payment.getStatus())) throw new ServiceException("Tagihan sudah ditutup.");

        Customer customer = activeCustomer(request.customerId());
        GroomingServiceEntity service = activeService(request.serviceId());
        validatePet(service, request.petType());
        boolean changedCustomer = !request.customerId().equals(booking.getCustomer().getId());
        if (changedCustomer && booking.getPublicTokenHash() != null) {
            throw new ServiceException("Pelanggan booking online tidak dapat diganti karena booking terikat pada sesi pemesan. "
                    + "Batalkan booking yang belum dibayar dan buat booking baru untuk pelanggan lain.");
        }
        boolean changedService = !request.serviceId().equals(booking.getGroomingService().getId());
        BigDecimal price = validatePrice(changedService ? service.getPrice() : booking.getPrice());
        ensureSlotAvailable(request.bookingDate(), slot, id);
        requireFuture(request.bookingDate(), slot);
        String email = normalizeEmail(request.customerEmail(), false);
        if (email == null) email = changedCustomer ? normalizeEmail(customer.getEmail(), false) : booking.getCustomerEmailSnapshot();

        if (payment != null) {
            // Pindah ke jam yang lebih dekat memperpendek tenggat; pindah ke
            // tanggal lain tidak memberikan tambahan waktu pembayaran.
            LocalDateTime deadline = request.bookingDate().atTime(slot.getStartTime());
            if (booking.getPaymentExpiresAt() != null && booking.getPaymentExpiresAt().isBefore(deadline)) {
                deadline = booking.getPaymentExpiresAt();
            }
            ledger.shortenDeadline(payment, deadline);
            booking.setPaymentExpiresAt(payment.getExpiresAt());
            if (expireIfDueLocked(booking)) throw new BookingExpiredException();
        }

        if (changedCustomer) {
            booking.setCustomer(customer); booking.setCustomerNameSnapshot(customer.getName());
            booking.setCustomerPhoneSnapshot(customer.getPhone());
        }
        if (changedService) { booking.setGroomingService(service); booking.setServiceNameSnapshot(service.getName()); }
        booking.setCustomerEmailSnapshot(email); booking.setPrice(price); booking.setPetName(request.petName().trim());
        booking.setPetType(request.petType()); booking.setBookingDate(request.bookingDate());
        booking.setSlotCode(slot.getCode()); booking.setNotes(trim(request.notes())); booking.markUpdated();
        if (payment != null) {
            // Harga yang berubah menghasilkan QR baru tanpa memperpanjang batas bayar.
            ledger.updatePending(payment, price, booking.getCustomerNameSnapshot());
        }
        return GroomingBookingResponse.from(save(booking));
    }

    @Transactional(noRollbackFor = BookingExpiredException.class)
    public GroomingBookingResponse updateBookingStatus(Long id, GroomingBookingStatusRequest request) {
        if (request == null || request.status() == null) throw new ServiceException("Status booking wajib diisi.");
        lockCalendar();
        GroomingBooking booking = findForUpdate(id);
        boolean expired = expireIfDueLocked(booking);
        BookingStatus target = request.status();
        if (booking.getStatus() == target) return GroomingBookingResponse.from(booking);
        if (expired) throw new BookingExpiredException();
        PaymentTransaction payment = ledger.findLocked("BOOKING", id).orElse(null);
        if (target == BookingStatus.CANCELLED) {
            requireUnpaid(booking, payment);
            if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.CONFIRMED)
                throw new ServiceException("Booking ini tidak dapat dibatalkan.");
            if (payment != null && "PENDING".equals(payment.getStatus())) ledger.markCancelled(payment);
            booking.setStatus(BookingStatus.CANCELLED);
            if (booking.getPaymentStatus() == PaymentStatus.UNPAID) booking.setPaymentStatus(PaymentStatus.CANCELLED);
        } else {
            if (booking.getPaymentStatus() != PaymentStatus.PAID)
                throw new ServiceException("Booking perlu dibayar sebelum dikonfirmasi atau diselesaikan.");
            boolean allowed = booking.getStatus() == BookingStatus.PENDING && target == BookingStatus.CONFIRMED
                || booking.getStatus() == BookingStatus.CONFIRMED && target == BookingStatus.COMPLETED;
            if (!allowed) throw new ServiceException("Perubahan status booking tidak diperbolehkan.");
            booking.setStatus(target);
            if (target == BookingStatus.COMPLETED) booking.setCompletedAt(ledger.now());
        }
        return GroomingBookingResponse.from(save(booking));
    }

    @Transactional
    public void deleteBooking(Long id) {
        lockCalendar();
        GroomingBooking booking = findForUpdate(id);
        expireIfDueLocked(booking);
        PaymentTransaction payment = ledger.findLocked("BOOKING", id).orElse(null);
        requireUnpaid(booking, payment);
        if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.CANCELLED)
            throw new ServiceException("Booking harus PENDING atau CANCELLED sebelum dihapus.");
        if (payment != null && "PENDING".equals(payment.getStatus())) ledger.markCancelled(payment);
        booking.setStatus(BookingStatus.CANCELLED);
        if (booking.getPaymentStatus() == PaymentStatus.UNPAID) booking.setPaymentStatus(PaymentStatus.CANCELLED);
        booking.setDeleted(true);
        save(booking);
    }

    @Transactional
    public PaymentResponse paymentForAdmin(Long id) {
        lockCalendar();
        GroomingBooking booking = findForUpdate(id);
        expireIfDueLocked(booking);
        return ledger.response(requirePayment(booking), true);
    }

    @Transactional
    public PaymentResponse payMock(Long id, String paymentNumber) {
        lockCalendar();
        GroomingBooking booking = findForUpdate(id);
        PaymentTransaction payment = requirePayment(booking);
        if (expireIfDueLocked(booking)) return ledger.response(payment, true);
        if ("PAID".equals(payment.getStatus())) {
            ledger.markPaid(payment, paymentNumber);
            return ledger.response(payment, true);
        }
        if ("EXPIRED".equals(payment.getStatus()) || "CANCELLED".equals(payment.getStatus()))
            return ledger.response(payment, true);
        if (booking.getStatus() != BookingStatus.PENDING || booking.getPaymentStatus() != PaymentStatus.UNPAID)
            throw new ServiceException("Booking tidak dapat dibayar pada status ini.");
        if (payment.getAmount().compareTo(booking.getPrice()) != 0)
            throw new ServiceException("Jumlah tagihan tidak sesuai harga booking.");
        if (!ledger.markPaid(payment, paymentNumber)) {
            expire(booking, payment);
            return ledger.response(payment, true);
        }
        booking.setPaymentStatus(PaymentStatus.PAID); booking.setPaidAt(payment.getPaidAt());
        booking.setStatus(BookingStatus.CONFIRMED);
        save(booking);
        return ledger.response(payment, true);
    }

    @Transactional
    public PaymentResponse expirePayment(Long id) {
        lockCalendar();
        GroomingBooking booking = bookings.findByIdForUpdate(id)
            .orElseThrow(() -> new ServiceException("Booking tidak ditemukan."));
        entityManager.refresh(booking, LockModeType.PESSIMISTIC_WRITE);
        expireIfDueLocked(booking);
        return ledger.response(requirePayment(booking), false);
    }

    private PaymentTransaction requirePayment(GroomingBooking booking) {
        return ledger.findLocked("BOOKING", booking.getId()).orElseThrow(() -> new OrderApiException(
            HttpStatus.NOT_FOUND, "Booking lama ini belum mempunyai tagihan QR. Status pembayaran belum dicatat."));
    }

    private void expireDueLocked() {
        for (GroomingBooking booking : bookings.findByPaymentStatusAndPaymentExpiresAtLessThanEqualOrderByIdAsc(
                PaymentStatus.UNPAID, ledger.now())) {
            entityManager.refresh(booking, LockModeType.PESSIMISTIC_WRITE);
            if (!booking.isDeleted()) expireIfDueLocked(booking);
        }
    }

    private boolean expireIfDueLocked(GroomingBooking booking) {
        if (booking.getPaymentStatus() != PaymentStatus.UNPAID) return false;
        PaymentTransaction payment = ledger.findLocked("BOOKING", booking.getId()).orElse(null);
        if (payment != null && "PAID".equals(payment.getStatus())) {
            // Jangan melepaskan slot yang pembayaran ledger-nya sudah berhasil.
            booking.setPaymentStatus(PaymentStatus.PAID); booking.setPaidAt(payment.getPaidAt());
            if (booking.getStatus() == BookingStatus.PENDING) booking.setStatus(BookingStatus.CONFIRMED);
            save(booking); return false;
        }
        if (payment != null && "CANCELLED".equals(payment.getStatus())) {
            booking.setPaymentStatus(PaymentStatus.CANCELLED);
            booking.setStatus(BookingStatus.CANCELLED);
            save(booking); return false;
        }
        boolean due = booking.getPaymentExpiresAt() != null && !ledger.now().isBefore(booking.getPaymentExpiresAt());
        if (payment != null) due = due || ledger.isDue(payment) || "EXPIRED".equals(payment.getStatus());
        if (!due) return false;
        expire(booking, payment);
        return true;
    }

    private void expire(GroomingBooking booking, PaymentTransaction payment) {
        if (payment != null && "PENDING".equals(payment.getStatus())) ledger.markExpired(payment);
        booking.setPaymentStatus(PaymentStatus.EXPIRED);
        booking.setStatus(BookingStatus.CANCELLED);
        save(booking);
    }

    private void requireUnpaid(GroomingBooking booking, PaymentTransaction payment) {
        if (booking.getPaymentStatus() == PaymentStatus.PAID || payment != null && "PAID".equals(payment.getStatus()))
            throw new ServiceException("Booking yang telah dibayar dipertahankan sebagai riwayat dan tidak dapat diubah, dibatalkan, atau dihapus.");
    }

    private GroomingBooking findForUpdate(Long id) {
        if (id == null || id <= 0) throw new ServiceException("ID booking harus lebih dari 0.");
        GroomingBooking booking = bookings.findByIdForUpdate(id)
            .orElseThrow(() -> new ServiceException("Booking tidak ditemukan."));
        // OSIV dapat mempertahankan entity dari pengecekan token pada transaksi
        // sebelumnya dalam request yang sama. Baca ulang setelah kunci diperoleh.
        entityManager.refresh(booking, LockModeType.PESSIMISTIC_WRITE);
        if (booking.isDeleted()) throw new OrderApiException(HttpStatus.GONE, "Booking sudah dihapus.");
        return booking;
    }

    private GroomingSlot validateRequest(GroomingBookingRequest request) {
        if (request == null) throw new ServiceException("Data booking wajib diisi.");
        if (request.customerId() == null || request.customerId() <= 0 || request.serviceId() == null || request.serviceId() <= 0)
            throw new ServiceException("Pilih pelanggan dan layanan yang valid.");
        if (request.petName() == null || request.petName().isBlank() || request.petName().length() > 100)
            throw new ServiceException("Nama hewan wajib diisi, maksimal 100 karakter.");
        if (request.petType() != PetType.CAT && request.petType() != PetType.DOG)
            throw new ServiceException("Jenis hewan harus kucing atau anjing.");
        if (request.notes() != null && request.notes().length() > 1000) throw new ServiceException("Catatan maksimal 1000 karakter.");
        normalizeEmail(request.customerEmail(), false);
        validateDate(request.bookingDate());
        return slot(request.slotCode());
    }
    private void validateDate(LocalDate date) {
        if (date == null || date.getYear() < 1000 || date.getYear() > 9999) throw new ServiceException("Tanggal tidak valid.");
    }
    private GroomingSlot slot(String code) {
        return GroomingSlot.fromCode(code).orElseThrow(() -> new ServiceException("Pilih jam 0900, 1100, 1300, atau 1500."));
    }
    private String key(LocalDate date, GroomingSlot slot) { return date + "_" + slot.getCode(); }
    private void requireFuture(LocalDate date, GroomingSlot slot) {
        if (!date.atTime(slot.getStartTime()).isAfter(ledger.now())) throw new ServiceException("Pilih jadwal yang belum dimulai (WIB).");
    }
    private void ensureSlotAvailable(LocalDate date, GroomingSlot slot, Long exceptId) {
        if (blocks.existsByScheduleDateAndSlotCode(date, slot.getCode())) throw new ServiceException("Jam ini ditutup admin. Pilih jadwal lain.");
        boolean occupied = exceptId == null ? bookings.existsByActiveSlotKey(key(date, slot))
                : bookings.existsByActiveSlotKeyAndIdNot(key(date, slot), exceptId);
        if (occupied) throw new ServiceException("Jam ini sedang ditahan atau sudah penuh. Pilih jadwal lain.");
    }
    private Customer activeCustomer(Long id) {
        Customer value = customers.findById(id).orElseThrow(() -> new ServiceException("Pelanggan tidak ditemukan."));
        if (!Boolean.TRUE.equals(value.getActive())) throw new ServiceException("Pelanggan sedang tidak aktif.");
        return value;
    }
    private GroomingServiceEntity activeService(Long id) {
        GroomingServiceEntity value = services.findById(id).orElseThrow(() -> new ServiceException("Layanan tidak ditemukan."));
        if (!Boolean.TRUE.equals(value.getActive())) throw new ServiceException("Layanan sedang tidak aktif.");
        return value;
    }
    private void validatePet(GroomingServiceEntity service, PetType type) {
        if (service.getPetType() != PetType.BOTH && service.getPetType() != type) throw new ServiceException("Layanan tidak sesuai dengan jenis hewan.");
    }
    private BigDecimal validatePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0 || price.compareTo(MAX_PRICE) > 0) throw new ServiceException("Harga layanan tidak valid.");
        try { return price.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException exception) { throw new ServiceException("Harga layanan maksimal dua angka desimal."); }
    }
    public String normalizeEmail(String value, boolean required) {
        String email = trim(value);
        if (email == null) {
            if (required) throw new ServiceException("Email wajib diisi.");
            return null;
        }
        if (email.length() > 150 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new ServiceException("Format email tidak valid, maksimal 150 karakter.");
        return email;
    }
    private GroomingBooking save(GroomingBooking booking) {
        try { return bookings.saveAndFlush(booking); }
        catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause.getMessage() != null && cause.getMessage().toLowerCase(Locale.ROOT).contains("uk_grooming_bookings_active_slot"))
                    throw new ServiceException("Jam grooming sudah terisi. Pilih jadwal lain.");
                if (cause.getCause() == cause) break;
            }
            throw exception;
        }
    }
    private String trim(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    // Hanya exception ini tidak melakukan rollback: pelepasan slot kedaluwarsa
    // harus tetap tersimpan walaupun permintaan edit ditolak.
    public static final class BookingExpiredException extends OrderApiException {
        private static final long serialVersionUID = 1L;
        public BookingExpiredException() { super(HttpStatus.CONFLICT, "Waktu pembayaran habis. Slot sudah dilepas; buat booking baru."); }
    }
}