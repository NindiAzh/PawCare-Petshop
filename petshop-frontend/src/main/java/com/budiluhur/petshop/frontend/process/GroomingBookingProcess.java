package com.budiluhur.petshop.frontend.process;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import com.budiluhur.petshop.frontend.model.GroomingBookingForm;
import com.budiluhur.petshop.frontend.model.GroomingBookingResponse;

@Service
public class GroomingBookingProcess {

    private static final Set<String> STATUSES =
            Set.of("PENDING", "CONFIRMED", "COMPLETED", "CANCELLED");
    private static final Set<String> SLOT_CODES =
            Set.of("0900", "1100", "1300", "1500");

    private final RestTemplate restTemplate;
    private final String resourceUrl;
    private final String internalKey;

    public GroomingBookingProcess(RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl,
            @Value("${pawcare.internal-key:${PAWCARE_INTERNAL_KEY:}}") String internalKey) {
        this.internalKey = internalKey;
        this.restTemplate = restTemplate;
        this.resourceUrl = baseUrl.trim().replaceAll("/+$", "")
                + "/grooming-booking";
    }

    public List<GroomingBookingResponse> getAllBookings() {
        ResponseEntity<ApiResponse<List<GroomingBookingResponse>>> response =
                restTemplate.exchange(resourceUrl + "/getAll", HttpMethod.GET,
                        jsonRequest(null), new ParameterizedTypeReference<
                                ApiResponse<List<GroomingBookingResponse>>>() { });

        List<GroomingBookingResponse> bookings = readEnvelope(response).data();
        if (bookings == null) throw invalidResponse();

        Set<Long> ids = new HashSet<>();
        for (GroomingBookingResponse booking : bookings) {
            validateBooking(booking);
            if (!ids.add(booking.id())) throw invalidResponse();
        }
        return List.copyOf(bookings);
    }

    public GroomingBookingResponse getBookingById(Long id) {
        requireId(id);
        return requestBooking("/getById/" + id, HttpMethod.GET, null, id, null);
    }

    public GroomingBookingResponse addBooking(GroomingBookingForm form) {
        requireForm(form);
        GroomingBookingResponse booking = requestBooking(
                "/add", HttpMethod.POST, formPayload(form), null, "PENDING");
        verifySavedForm(booking, form);
        return booking;
    }

    public GroomingBookingResponse updateBooking(Long id, GroomingBookingForm form) {
        requireId(id);
        requireForm(form);
        GroomingBookingResponse booking = requestBooking(
                "/update/" + id, HttpMethod.PUT, formPayload(form), id, null);
        if (!"EXPIRED".equals(booking.paymentStatus())) verifySavedForm(booking, form);
        return booking;
    }

    public GroomingBookingResponse updateStatus(Long id, String status) {
        requireId(id);
        if (status == null || !STATUSES.contains(status)) {
            throw new RestClientException("Status booking tidak valid.");
        }
        return requestBooking("/" + id + "/status", HttpMethod.PUT,
                Map.of("status", status), id, status);
    }

    public void deleteBooking(Long id) {
        requireId(id);
        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                resourceUrl + "/deleteById/" + id, HttpMethod.DELETE, jsonRequest(null),
                new ParameterizedTypeReference<ApiResponse<Object>>() { });
        if (readEnvelope(response).data() != null) throw invalidResponse();
    }

    private GroomingBookingResponse requestBooking(String path, HttpMethod method,
            Object payload, Long expectedId, String expectedStatus) {
        ResponseEntity<ApiResponse<GroomingBookingResponse>> response =
                restTemplate.exchange(resourceUrl + path, method,
                        jsonRequest(payload),
                        new ParameterizedTypeReference<
                                ApiResponse<GroomingBookingResponse>>() { });

        GroomingBookingResponse booking = readEnvelope(response).data();
        validateBooking(booking);
        if ((expectedId != null && !expectedId.equals(booking.id()))
                || (expectedStatus != null && !expectedStatus.equals(booking.status()))) {
            throw invalidResponse();
        }
        return booking;
    }

    private HttpEntity<Object> jsonRequest(Object payload) {
        if (internalKey == null || !internalKey.matches("[\u0021-\u007e]{32,256}")) {
            throw new RestClientException("Konfigurasi kunci API internal belum valid.");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-PawCare-Admin-Key", internalKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return new HttpEntity<>(payload, headers);
    }

    private Map<String, Object> formPayload(GroomingBookingForm form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("customerId", form.getCustomerId());
        payload.put("customerEmail", form.getCustomerEmail());
        payload.put("serviceId", form.getServiceId());
        payload.put("petName", form.getPetName());
        payload.put("petType", form.getPetType());
        payload.put("bookingDate", form.getBookingDate() == null
                ? null : form.getBookingDate().toString());
        payload.put("slotCode", form.getSlotCode());
        payload.put("notes", form.getNotes());
        return payload;
    }

    private <T> ApiResponse<T> readEnvelope(ResponseEntity<ApiResponse<T>> response) {
        ApiResponse<T> body = response == null ? null : response.getBody();
        if (response == null || response.getStatusCode().value() != 200
                || body == null || body.status() == null
                || !Integer.valueOf(200).equals(body.status().responseCode())) {
            throw invalidResponse();
        }
        return body;
    }

    private void validateBooking(GroomingBookingResponse booking) {
        if (booking == null || !positive(booking.id())
                || !positive(booking.customerId()) || !positive(booking.serviceId())
                || blank(booking.bookingNumber()) || blank(booking.customerName())
                || blank(booking.customerPhone()) || blank(booking.serviceName())
                || blank(booking.petName()) || blank(booking.slotLabel())
                || !("CAT".equals(booking.petType()) || "DOG".equals(booking.petType()))
                || booking.bookingDate() == null
                || booking.bookingDate().getYear() < 1000
                || booking.bookingDate().getYear() > 9999
                || booking.slotCode() == null || !SLOT_CODES.contains(booking.slotCode())
                || booking.price() == null || booking.price().signum() <= 0
                || booking.status() == null || !STATUSES.contains(booking.status())) {
            throw invalidResponse();
        }
    }

    private void verifySavedForm(GroomingBookingResponse booking, GroomingBookingForm form) {
        String petName = form.getPetName() == null ? null : form.getPetName().trim();
        if (!Objects.equals(booking.customerId(), form.getCustomerId())
                || !Objects.equals(booking.serviceId(), form.getServiceId())
                || !Objects.equals(booking.petName(), petName)
                || !Objects.equals(booking.petType(), form.getPetType())
                || !Objects.equals(booking.bookingDate(), form.getBookingDate())
                || !Objects.equals(booking.slotCode(), form.getSlotCode())) {
            throw invalidResponse();
        }
    }

    private void requireId(Long id) {
        if (!positive(id)) throw new RestClientException("ID booking harus lebih dari 0.");
    }

    private void requireForm(GroomingBookingForm form) {
        if (form == null) throw new RestClientException("Formulir booking wajib diisi.");
    }

    private boolean positive(Long value) { return value != null && value > 0; }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private RestClientException invalidResponse() {
        return new RestClientException("Respons booking dari backend tidak lengkap atau tidak sesuai.");
    }
}