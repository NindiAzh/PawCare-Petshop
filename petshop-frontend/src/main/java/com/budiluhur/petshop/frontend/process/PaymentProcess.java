package com.budiluhur.petshop.frontend.process;
import com.budiluhur.petshop.frontend.model.MonthlyPaymentSummaryResponse;

import java.time.LocalDate;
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
import com.budiluhur.petshop.frontend.model.PaymentResponse;
import com.budiluhur.petshop.frontend.model.PaymentSummaryResponse;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Service
public class PaymentProcess {
    private final RestTemplate rest;
    private final String base;
    private final String internalKey;
    public PaymentProcess(RestTemplate rest, @Value("${petshop.api.base-url}") String base,
            @Value("${pawcare.internal-key:${PAWCARE_INTERNAL_KEY:}}") String internalKey) {
        this.rest = rest;
        this.base = base.trim().replaceAll("/+$", "");
        this.internalKey = internalKey;
    }
    public PaymentResponse getOrder(Long id, String token) {
        return payment("/public/order/" + id(id) + "/payment", HttpMethod.GET, null, false, "X-Order-Token", token);
    }
    public PaymentResponse payOrder(Long id, String token, String number) {
        return payment("/public/order/" + id(id) + "/payment/pay", HttpMethod.POST, number(number), false, "X-Order-Token", token);
    }
    public PaymentResponse getBooking(Long id, String token) {
        return payment("/public/grooming-booking/" + id(id) + "/payment", HttpMethod.GET, null, false, "X-Booking-Token", token);
    }
    public PaymentResponse payBooking(Long id, String token, String number) {
        return payment("/public/grooming-booking/" + id(id) + "/payment/pay", HttpMethod.POST, number(number), false, "X-Booking-Token", token);
    }
    public PaymentResponse getAdmin(String type, Long id) {
        return payment("/payment/" + type(type) + "/" + id(id), HttpMethod.GET, null, true, null, null);
    }
    public PaymentResponse payAdmin(String type, Long id, String number) {
        return payment("/payment/" + type(type) + "/" + id(id) + "/pay", HttpMethod.POST, number(number), true, null, null);
    }
    public List<PaymentResponse> history() {
        List<PaymentResponse> values = data(rest.exchange(base + "/payment/getAll", HttpMethod.GET,
                request(null, true, null, null), new ParameterizedTypeReference<ApiResponse<List<PaymentResponse>>>() { }));
        values.forEach(this::validate);
        return List.copyOf(values);
    }
    public PaymentSummaryResponse summary() {
        PaymentSummaryResponse value = data(rest.exchange(base + "/payment/summary", HttpMethod.GET,
                request(null, true, null, null), new ParameterizedTypeReference<ApiResponse<PaymentSummaryResponse>>() { }));
        if (value.totalPaidAmount() == null || value.totalProductAmount() == null || value.totalGroomingAmount() == null
                || value.qrisAmount() == null || value.cashAmount() == null || value.legacyAmount() == null
                || value.todayAmount() == null || value.onlineAmount() == null || value.offlineAmount() == null
                || value.totalPaidAmount().signum() < 0 || value.paidCount() < 0) throw invalid();
        return value;
    }
    public MonthlyPaymentSummaryResponse monthlySummary(
            int year,
            int month) {

        MonthlyPaymentSummaryResponse value = data(rest.exchange(
                base + "/payment/monthly-summary?year={year}&month={month}",
                HttpMethod.GET,
                request(null, true, null, null),
                new ParameterizedTypeReference<
                        ApiResponse<MonthlyPaymentSummaryResponse>>() { },
                year,
                month));

        if (value.year() != year
                || value.month() != month
                || value.qrisAmount() == null
                || value.cashAmount() == null
                || value.totalAmount() == null
                || value.otherAmount() == null
                || value.firstPaymentYear() < 1000
                || value.firstPaymentYear() > 9999) {

            throw invalid();
        }

        if (value.qrisAmount().signum() < 0
                || value.cashAmount().signum() < 0
                || value.totalAmount().signum() < 0
                || value.otherAmount().signum() < 0
                || value.qrisAmount()
                        .add(value.cashAmount())
                        .add(value.otherAmount())
                        .compareTo(value.totalAmount()) != 0) {

            throw invalid();
        }

        return value;
    }
    public List<ScheduleSlot> schedule(LocalDate date) {
        List<ScheduleSlot> values = data(rest.exchange(base + "/grooming-schedule?date={date}", HttpMethod.GET,
                request(null, true, null, null), new ParameterizedTypeReference<ApiResponse<List<ScheduleSlot>>>() { }, date.toString()));
        if (values.size() != 4 || values.stream().anyMatch(s -> s == null || s.slotCode() == null || s.label() == null
                || s.available() == null || s.closed() == null)) throw invalid();
        return List.copyOf(values);
    }
    public void setClosed(LocalDate date, String code, boolean closed) {
        if (!Set.of("0900", "1100", "1300", "1500").contains(code)) throw new RestClientException("Jam grooming tidak valid.");
        ResponseEntity<ApiResponse<Object>> response = rest.exchange(base + "/grooming-schedule", HttpMethod.PUT,
                request(Map.of("date", date.toString(), "slotCode", code, "closed", closed), true, null, null),
                new ParameterizedTypeReference<ApiResponse<Object>>() { });
        envelope(response);
    }
    private PaymentResponse payment(String path, HttpMethod method, Object body, boolean admin, String header, String token) {
        PaymentResponse result = data(rest.exchange(base + path, method, request(body, admin, header, token),
                new ParameterizedTypeReference<ApiResponse<PaymentResponse>>() { }));
        validate(result);
        return result;
    }
    private HttpEntity<Object> request(Object body, boolean admin, String tokenHeader, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (body != null) headers.setContentType(MediaType.APPLICATION_JSON);
        if (admin) {
            if (internalKey == null || !internalKey.matches("[\\x21-\\x7E]{32,256}"))
                throw new RestClientException("Atur PAWCARE_INTERNAL_KEY yang sama pada backend dan frontend.");
            headers.set("X-PawCare-Admin-Key", internalKey);
        }
        if (tokenHeader != null) {
            if (token == null || !token.matches("[0-9a-f]{64}")) throw new RestClientException("Sesi transaksi tidak valid.");
            headers.set(tokenHeader, token);
        }
        return new HttpEntity<>(body, headers);
    }
    private void validate(PaymentResponse value) {
        if (value == null || value.id() == null || value.id() < 1 || value.subjectId() == null || value.subjectId() < 1
                || value.paymentNumber() == null || value.paymentNumber().isBlank() || value.amount() == null || value.amount().signum() < 0
                || value.status() == null || !Set.of("PENDING", "PAID", "EXPIRED", "CANCELLED").contains(value.status())
                || value.serverNow() == null) throw invalid();
        if (value.qrImageDataUri() != null && (!value.qrImageDataUri().startsWith("data:image/png;base64,")
                || value.qrImageDataUri().length() > 500000)) throw invalid();
    }
    private Map<String, String> number(String value) {
        if (value == null || value.isBlank() || value.length() > 100) throw new RestClientException("Nomor pembayaran tidak valid. Muat ulang halaman.");
        return Map.of("paymentNumber", value);
    }
    private String type(String type) {
        if (!Set.of("ORDER", "BOOKING").contains(type)) throw new RestClientException("Jenis transaksi tidak valid.");
        return type;
    }
    private Long id(Long id) {
        if (id == null || id < 1) throw new RestClientException("ID transaksi tidak valid.");
        return id;
    }
    private <T> ApiResponse<T> envelope(ResponseEntity<ApiResponse<T>> response) {
        ApiResponse<T> body = response.getBody();
        if (response.getStatusCode().value() != 200 || body == null || body.status() == null
                || !Integer.valueOf(200).equals(body.status().responseCode())) throw invalid();
        return body;
    }
    private <T> T data(ResponseEntity<ApiResponse<T>> response) {
        T result = envelope(response).data();
        if (result == null) throw invalid();
        return result;
    }
    private RestClientException invalid() { return new RestClientException("Respons pembayaran atau jadwal belum sesuai. Muat ulang halaman."); }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScheduleSlot(String slotCode, String label, Boolean available, String reason, Boolean closed) {
        public String getSlotCode() { return slotCode; }
        public String getLabel() { return label; }
        public Boolean getAvailable() { return available; }
        public Boolean getClosed() { return closed; }
        public String getReason() { return reason; }
        @JsonIgnore public String getReasonLabel() {
            return switch (reason == null ? "" : reason) {
                case "AVAILABLE" -> "Tersedia";
                case "HELD" -> "Menunggu pembayaran";
                case "BOOKED" -> "Penuh";
                case "CLOSED" -> "Ditutup admin";
                case "PAST" -> "Sudah lewat";
                default -> "Tidak tersedia";
            };
        }
    }
}