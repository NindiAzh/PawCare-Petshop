package com.budiluhur.petshop.frontend.process;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.budiluhur.petshop.frontend.model.ApiResponse;
import com.budiluhur.petshop.frontend.model.GuestBookingForm;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Service
public class GuestBookingProcess {

    private static final Set<String> SLOT_CODES =
            Set.of("0900", "1100", "1300", "1500");
    private static final Set<String> PET_TYPES = Set.of("CAT", "DOG");

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public GuestBookingProcess(
            RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.trim().replaceAll("/+$", "");
    }

    public List<AvailableSlot> getAvailableSlots(LocalDate date) {
        ResponseEntity<ApiResponse<List<AvailableSlot>>> response =
                restTemplate.exchange(
                        baseUrl + "/grooming-booking/availableSlots?date={date}",
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<ApiResponse<List<AvailableSlot>>>() {
                        },
                        date.toString()
                );

        List<AvailableSlot> slots = requireData(
                response, "Respons daftar slot dari backend tidak sesuai.");

        if (slots.size() != SLOT_CODES.size()) {
            throw new RestClientException("Daftar slot dari backend tidak lengkap.");
        }

        Set<String> seen = new HashSet<>();
        for (AvailableSlot slot : slots) {
            if (slot == null
                    || isBlank(slot.slotCode())
                    || !SLOT_CODES.contains(slot.slotCode())
                    || !seen.add(slot.slotCode())
                    || isBlank(slot.label())
                    || slot.available() == null) {
                throw new RestClientException("Data slot dari backend tidak valid.");
            }
        }

        return List.copyOf(slots);
    }

    public BookingReceipt addBooking(GuestBookingForm form, String token) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("bookingToken", token);
        payload.put("customerEmail", form.getCustomerEmail());
        payload.put("customerName", form.getCustomerName());
        payload.put("customerPhone", form.getCustomerPhone());
        payload.put("serviceId", form.getServiceId());
        payload.put("petName", form.getPetName());
        payload.put("petType", form.getPetType());
        payload.put("bookingDate", form.getBookingDate().toString());
        payload.put("slotCode", form.getSlotCode());
        payload.put("notes", form.getNotes());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<ApiResponse<BookingReceipt>> response =
                restTemplate.exchange(
                        baseUrl + "/public/grooming-booking/add",
                        HttpMethod.POST,
                        new HttpEntity<>(payload, headers),
                        new ParameterizedTypeReference<ApiResponse<BookingReceipt>>() {
                        }
                );

        BookingReceipt receipt = requireData(
                response, "Respons booking dari backend tidak sesuai.");

        if (receipt.id() == null || receipt.id() < 1 || isBlank(receipt.bookingNumber())
                || isBlank(receipt.serviceName())
                || isBlank(receipt.petName())
                || isBlank(receipt.petType())
                || !PET_TYPES.contains(receipt.petType())
                || receipt.bookingDate() == null
                || receipt.bookingDate().getYear() < 1000
                || receipt.bookingDate().getYear() > 9999
                || isBlank(receipt.slotCode())
                || !SLOT_CODES.contains(receipt.slotCode())
                || isBlank(receipt.slotLabel())
                || receipt.price() == null
                || receipt.price().signum() <= 0
                || receipt.status() == null || !Set.of("PENDING", "CONFIRMED", "COMPLETED", "CANCELLED").contains(receipt.status())
                || !receipt.bookingDate().equals(form.getBookingDate())
                || !receipt.slotCode().equals(form.getSlotCode())
                || !receipt.petType().equals(form.getPetType())
                || form.getPetName() == null
                || !receipt.petName().equals(form.getPetName().trim())) {
            throw new RestClientException("Data hasil booking dari backend tidak sesuai.");
        }

        return receipt;
    }

    public BookingReceipt getBooking(Long id, String token) {
        if (id == null || id < 1) throw new RestClientException("ID booking tidak valid.");
        return readPublic("/public/grooming-booking/" + id, token);
    }
    public BookingReceipt findByToken(String token) {
        return readPublic("/public/grooming-booking/by-token", token);
    }
    private BookingReceipt readPublic(String path, String token) {
        if (token == null || !token.matches("[0-9a-f]{64}")) throw new RestClientException("Sesi booking tidak valid.");
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Booking-Token", token);
        BookingReceipt receipt = requireData(restTemplate.exchange(baseUrl + path, HttpMethod.GET,
                new HttpEntity<>(headers), new ParameterizedTypeReference<ApiResponse<BookingReceipt>>() { }),
                "Respons booking tidak sesuai.");
        if (receipt.id() == null || receipt.id() < 1 || receipt.bookingNumber() == null || receipt.status() == null) throw new RestClientException("Respons booking tidak sesuai.");
        return receipt;
    }

    private <T> T requireData(
            ResponseEntity<ApiResponse<T>> response,
            String message) {
        ApiResponse<T> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(body.status().responseCode())
                || body.data() == null) {
            throw new RestClientException(message);
        }

        return body.data();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AvailableSlot(
            String slotCode,
            String label,
            Boolean available, String reason, Boolean closed
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BookingReceipt(
            Long id,
            String bookingNumber,
            String serviceName,
            String petName,
            String petType,
            LocalDate bookingDate,
            String slotCode,
            String slotLabel,
            BigDecimal price,
            String status, String customerEmail, String paymentStatus, OffsetDateTime paymentExpiresAt, OffsetDateTime paidAt
    ) {
        public Long getId() { return id; }
        public String getBookingNumber() { return bookingNumber; }
        public String getServiceName() { return serviceName; }
        public String getPetName() { return petName; }
        public String getPetType() { return petType; }
        public LocalDate getBookingDate() { return bookingDate; }
        public String getSlotCode() { return slotCode; }
        public String getSlotLabel() { return slotLabel; }
        public BigDecimal getPrice() { return price; }
        public String getStatus() { return status; }
        public String getCustomerEmail() { return customerEmail; }
        public String getPaymentStatus() { return paymentStatus; }
    }
}