package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.budiluhur.petshop.backend.dto.AvailableSlotResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingRequest;
import com.budiluhur.petshop.backend.dto.GroomingBookingResponse;
import com.budiluhur.petshop.backend.dto.GroomingBookingStatusRequest;
import com.budiluhur.petshop.backend.entity.Customer;
import com.budiluhur.petshop.backend.entity.GroomingBooking;
import com.budiluhur.petshop.backend.entity.GroomingServiceEntity;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.model.BookingStatus;
import com.budiluhur.petshop.backend.model.GroomingSlot;
import com.budiluhur.petshop.backend.model.PetType;
import com.budiluhur.petshop.backend.repository.CustomerRepository;
import com.budiluhur.petshop.backend.repository.GroomingBookingRepository;
import com.budiluhur.petshop.backend.repository.GroomingServiceRepository;

@Service
@Transactional(readOnly = true)
public class GroomingBookingService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    private static final BigDecimal MAX_PRICE =
            new BigDecimal("9999999999999.99");

    private static final String SLOT_CONSTRAINT =
            "uk_grooming_bookings_active_slot";

    private final GroomingBookingRepository groomingBookingRepository;
    private final CustomerRepository customerRepository;
    private final GroomingServiceRepository groomingServiceRepository;

    public GroomingBookingService(
            GroomingBookingRepository groomingBookingRepository,
            CustomerRepository customerRepository,
            GroomingServiceRepository groomingServiceRepository) {

        this.groomingBookingRepository = groomingBookingRepository;
        this.customerRepository = customerRepository;
        this.groomingServiceRepository = groomingServiceRepository;
    }

    public List<GroomingBookingResponse> getAllBookings() {
        return groomingBookingRepository
                .findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .map(GroomingBookingResponse::from)
                .toList();
    }

    public GroomingBookingResponse getBookingById(Long id) {
        return GroomingBookingResponse.from(findBooking(id));
    }

    public List<AvailableSlotResponse> getAvailableSlots(LocalDate date) {
        validateDate(date);

        LocalDateTime now = LocalDateTime.now(ZONE);

        if (date.isBefore(now.toLocalDate())) {
            throw new ServiceException(
                    "Tanggal pemeriksaan slot tidak boleh sebelum hari ini."
            );
        }

        Set<String> occupiedSlots = new HashSet<>(
                groomingBookingRepository.findOccupiedSlotCodesByDate(date)
        );

        List<AvailableSlotResponse> result = new ArrayList<>();

        for (GroomingSlot slot : GroomingSlot.values()) {
            boolean available =
                    date.atTime(slot.getStartTime()).isAfter(now)
                    && !occupiedSlots.contains(slot.getCode());

            result.add(AvailableSlotResponse.from(slot, available));
        }

        return result;
    }

    @Transactional
    public GroomingBookingResponse addBooking(
            GroomingBookingRequest request) {

        GroomingSlot slot = validateRequest(request);
        Customer customer = findActiveCustomer(request.customerId());
        GroomingServiceEntity service =
                findActiveService(request.serviceId());

        validatePetCompatibility(service, request.petType());
        BigDecimal price = validatePrice(service.getPrice());

        ensureSlotAvailable(request.bookingDate(), slot, null);
        requireFutureSlot(request.bookingDate(), slot);

        GroomingBooking booking = new GroomingBooking();

        booking.setBookingNumber(
                "GRM-" + UUID.randomUUID().toString().replace("-", "")
        );
        booking.setCustomer(customer);
        booking.setCustomerNameSnapshot(customer.getName());
        booking.setCustomerPhoneSnapshot(customer.getPhone());
        booking.setGroomingService(service);
        booking.setServiceNameSnapshot(service.getName());
        booking.setPrice(price);
        booking.setPetName(request.petName().trim());
        booking.setPetType(request.petType());
        booking.setBookingDate(request.bookingDate());
        booking.setSlotCode(slot.getCode());
        booking.setStatus(BookingStatus.PENDING);
        booking.setNotes(trimOptional(request.notes()));

        return GroomingBookingResponse.from(saveBooking(booking));
    }

    @Transactional
    public GroomingBookingResponse updateBooking(
            Long id,
            GroomingBookingRequest request) {

        GroomingSlot slot = validateRequest(request);

        // Kunci booking sebelum membaca status dan data lamanya.
        GroomingBooking booking = findBookingForUpdate(id);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ServiceException(
                    "Hanya booking berstatus PENDING yang dapat diubah."
            );
        }

        boolean customerChanged =
                !request.customerId().equals(booking.getCustomer().getId());
        boolean serviceChanged =
                !request.serviceId().equals(
                        booking.getGroomingService().getId()
                );

        // Aturan edit: pelanggan dan layanan yang dipilih harus aktif.
        Customer customer = findActiveCustomer(request.customerId());
        GroomingServiceEntity service =
                findActiveService(request.serviceId());

        validatePetCompatibility(service, request.petType());

        // Layanan tetap sama: pertahankan harga transaksi sebelumnya.
        BigDecimal price = validatePrice(
                serviceChanged ? service.getPrice() : booking.getPrice()
        );

        ensureSlotAvailable(request.bookingDate(), slot, booking.getId());
        requireFutureSlot(request.bookingDate(), slot);

        // Seluruh pemeriksaan selesai sebelum entity diubah.
        if (customerChanged) {
            booking.setCustomer(customer);
            booking.setCustomerNameSnapshot(customer.getName());
            booking.setCustomerPhoneSnapshot(customer.getPhone());
        }

        if (serviceChanged) {
            booking.setGroomingService(service);
            booking.setServiceNameSnapshot(service.getName());
        }

        booking.setPrice(price);
        booking.setPetName(request.petName().trim());
        booking.setPetType(request.petType());
        booking.setBookingDate(request.bookingDate());
        booking.setSlotCode(slot.getCode());
        booking.setNotes(trimOptional(request.notes()));
        booking.markUpdated();

        return GroomingBookingResponse.from(saveBooking(booking));
    }

    @Transactional
    public GroomingBookingResponse updateBookingStatus(
            Long id,
            GroomingBookingStatusRequest request) {

        if (request == null || request.status() == null) {
            throw new ServiceException("Status booking wajib diisi.");
        }

        GroomingBooking booking = findBookingForUpdate(id);
        BookingStatus currentStatus = booking.getStatus();
        BookingStatus targetStatus = request.status();

        // Pengiriman status yang sama tidak mengubah waktu atau slot.
        if (currentStatus == targetStatus) {
            return GroomingBookingResponse.from(booking);
        }

        boolean allowed =
                (currentStatus == BookingStatus.PENDING
                        && (targetStatus == BookingStatus.CONFIRMED
                            || targetStatus == BookingStatus.CANCELLED))
                || (currentStatus == BookingStatus.CONFIRMED
                        && (targetStatus == BookingStatus.COMPLETED
                            || targetStatus == BookingStatus.CANCELLED));

        if (!allowed) {
            throw new ServiceException(
                    "Status booking tidak dapat diubah dari "
                    + currentStatus + " menjadi " + targetStatus + "."
            );
        }

        booking.setStatus(targetStatus);

        if (targetStatus == BookingStatus.COMPLETED) {
            booking.setCompletedAt(LocalDateTime.now(ZONE));
        }

        // Callback entity akan mengosongkan activeSlotKey saat CANCELLED.
        return GroomingBookingResponse.from(saveBooking(booking));
    }

    @Transactional
    public void deleteBooking(Long id) {
        GroomingBooking booking = findBookingForUpdate(id);

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            throw new ServiceException(
                    "Booking berstatus CONFIRMED harus dibatalkan "
                    + "terlebih dahulu sebelum dihapus."
            );
        }

        if (booking.getStatus() == BookingStatus.COMPLETED) {
            throw new ServiceException(
                    "Booking berstatus COMPLETED tidak dapat dihapus "
                    + "karena merupakan riwayat transaksi."
            );
        }

        if (booking.getStatus() != BookingStatus.PENDING
                && booking.getStatus() != BookingStatus.CANCELLED) {
            throw new ServiceException(
                    "Status booking tidak valid untuk penghapusan."
            );
        }

        groomingBookingRepository.delete(booking);
        groomingBookingRepository.flush();
    }

    private GroomingSlot validateRequest(GroomingBookingRequest request) {
        if (request == null) {
            throw new ServiceException("Data booking wajib diisi.");
        }

        if (request.customerId() == null || request.customerId() <= 0) {
            throw new ServiceException(
                    "ID pelanggan harus lebih besar dari 0."
            );
        }

        if (request.serviceId() == null || request.serviceId() <= 0) {
            throw new ServiceException(
                    "ID layanan grooming harus lebih besar dari 0."
            );
        }

        if (request.petName() == null || request.petName().isBlank()) {
            throw new ServiceException("Nama hewan wajib diisi.");
        }

        if (request.petName().length() > 100) {
            throw new ServiceException(
                    "Nama hewan maksimal 100 karakter."
            );
        }

        if (request.petType() != PetType.CAT
                && request.petType() != PetType.DOG) {
            throw new ServiceException(
                    "Jenis hewan untuk booking harus CAT atau DOG."
            );
        }

        validateDate(request.bookingDate());

        GroomingSlot slot = GroomingSlot.fromCode(request.slotCode())
                .orElseThrow(() -> new ServiceException(
                        "Kode slot harus 0900, 1100, 1300, atau 1500."
                ));

        if (request.notes() != null && request.notes().length() > 1000) {
            throw new ServiceException(
                    "Catatan maksimal 1000 karakter."
            );
        }

        return slot;
    }

    private void validateDate(LocalDate date) {
        if (date == null) {
            throw new ServiceException("Tanggal booking wajib diisi.");
        }

        if (date.getYear() < 1000 || date.getYear() > 9999) {
            throw new ServiceException(
                    "Tahun booking harus berada antara 1000 dan 9999."
            );
        }
    }

    private void requireFutureSlot(LocalDate date, GroomingSlot slot) {
        LocalDateTime start = date.atTime(slot.getStartTime());

        if (!start.isAfter(LocalDateTime.now(ZONE))) {
            throw new ServiceException(
                    "Tanggal dan jam mulai grooming harus setelah "
                    + "waktu sekarang (Asia/Jakarta)."
            );
        }
    }

    private void ensureSlotAvailable(
            LocalDate date,
            GroomingSlot slot,
            Long excludedBookingId) {

        String key = date + "_" + slot.getCode();

        boolean occupied = excludedBookingId == null
                ? groomingBookingRepository.existsByActiveSlotKey(key)
                : groomingBookingRepository
                        .existsByActiveSlotKeyAndIdNot(key, excludedBookingId);

        if (occupied) {
            throw new ServiceException(
                    "Slot grooming tersebut sudah terisi. "
                    + "Silakan pilih tanggal atau jam lain."
            );
        }
    }

    private Customer findActiveCustomer(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ServiceException(
                        "Pelanggan dengan ID " + id + " tidak ditemukan."
                ));

        if (!Boolean.TRUE.equals(customer.getActive())) {
            throw new ServiceException(
                    "Pelanggan dengan ID " + id + " sedang tidak aktif."
            );
        }

        return customer;
    }

    private GroomingServiceEntity findActiveService(Long id) {
        GroomingServiceEntity service = groomingServiceRepository.findById(id)
                .orElseThrow(() -> new ServiceException(
                        "Layanan grooming dengan ID " + id
                        + " tidak ditemukan."
                ));

        if (!Boolean.TRUE.equals(service.getActive())) {
            throw new ServiceException(
                    "Layanan grooming dengan ID " + id
                    + " sedang tidak aktif."
            );
        }

        return service;
    }

    private void validatePetCompatibility(
            GroomingServiceEntity service,
            PetType petType) {

        if (service.getPetType() != PetType.BOTH
                && service.getPetType() != petType) {
            throw new ServiceException(
                    "Layanan grooming yang dipilih tidak sesuai "
                    + "dengan jenis hewan."
            );
        }
    }

    private BigDecimal validatePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0
                || price.compareTo(MAX_PRICE) > 0) {
            throw new ServiceException(
                    "Harga layanan grooming tidak valid."
            );
        }

        try {
            return price.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ServiceException(
                    "Harga layanan grooming maksimal dua angka desimal."
            );
        }
    }

    private GroomingBooking findBooking(Long id) {
        validateBookingId(id);

        return groomingBookingRepository.findById(id)
                .orElseThrow(() -> new ServiceException(
                        "Booking grooming dengan ID " + id
                        + " tidak ditemukan."
                ));
    }

    private GroomingBooking findBookingForUpdate(Long id) {
        validateBookingId(id);

        return groomingBookingRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ServiceException(
                        "Booking grooming dengan ID " + id
                        + " tidak ditemukan."
                ));
    }

    private void validateBookingId(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                    "ID booking harus lebih besar dari 0."
            );
        }
    }

    private GroomingBooking saveBooking(GroomingBooking booking) {
        try {
            return groomingBookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException exception) {
            // Precheck dapat lolos pada dua request bersamaan.
            // Batas UNIQUE database tetap mencegah slot terisi dua kali.
            if (isSlotConstraintViolation(exception)) {
                throw new ServiceException(
                        "Slot grooming tersebut sudah terisi. "
                        + "Silakan pilih tanggal atau jam lain."
                );
            }

            throw exception;
        }
    }

    private boolean isSlotConstraintViolation(Throwable exception) {
        Throwable current = exception;

        while (current != null) {
            String message = current.getMessage();

            if (message != null
                    && message.toLowerCase(Locale.ROOT)
                            .contains(SLOT_CONSTRAINT)) {
                return true;
            }

            if (current.getCause() == current) {
                break;
            }

            current = current.getCause();
        }

        return false;
    }

    private String trimOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}