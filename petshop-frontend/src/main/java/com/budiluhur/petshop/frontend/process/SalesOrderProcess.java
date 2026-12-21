package com.budiluhur.petshop.frontend.process;

import java.math.BigDecimal;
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

import com.budiluhur.petshop.frontend.model.AdminOrderForm;
import com.budiluhur.petshop.frontend.model.ApiResponse;
import com.budiluhur.petshop.frontend.model.SalesOrderResponse;

@Service
public class SalesOrderProcess {
    private static final Set<String> STATUSES = Set.of("PENDING", "READY", "SHIPPED", "COMPLETED", "CANCELLED");
    private static final Set<String> PAYMENTS = Set.of("UNPAID", "PENDING_VERIFICATION", "PAID", "NOT_RECORDED", "EXPIRED", "CANCELLED");
    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalKey;

    public SalesOrderProcess(RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl,
            @Value("${pawcare.internal-key:${PAWCARE_INTERNAL_KEY:}}") String internalKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.trim().replaceAll("/+$", "");
        this.internalKey = internalKey;
    }

    public List<SalesOrderResponse> getAllOrders() {
        List<SalesOrderResponse> orders = data(restTemplate.exchange(baseUrl + "/order/getAll",
                HttpMethod.GET, request(null, true, null),
                new ParameterizedTypeReference<ApiResponse<List<SalesOrderResponse>>>() { }));
        if (orders == null) throw invalid();
        Set<Long> ids = new HashSet<>();
        orders.forEach(o -> { validate(o); if (!ids.add(o.id())) throw invalid(); });
        return List.copyOf(orders);
    }

    public SalesOrderResponse getOrder(Long id) {
        return order("/order/getById/" + requireId(id), HttpMethod.GET, null, true, null, id);
    }
    public SalesOrderResponse addOrder(AdminOrderForm form) {
        return order("/order/add", HttpMethod.POST, formPayload(form), true, null, null);
    }
    public SalesOrderResponse addPos(AdminOrderForm form, String token) {
        Map<String, Object> payload = formPayload(form);
        payload.put("fulfillmentType", "PICKUP");
        payload.put("deliveryAddress", null);
        payload.put("paymentMethod", form.getPaymentMethod());
        payload.put("cashReceived", form.getCashReceived());
        payload.put("checkoutToken", token);
        return order("/order/pos", HttpMethod.POST, payload, true, null, null);
    }
    public SalesOrderResponse updateOrder(Long id, AdminOrderForm form) {
        return order("/order/update/" + requireId(id), HttpMethod.PUT, formPayload(form), true, null, id);
    }
    public SalesOrderResponse updateStatus(Long id, String status) {
        if (status == null || !STATUSES.contains(status)) throw new RestClientException("Status pesanan tidak valid.");
        SalesOrderResponse order = order("/order/" + requireId(id) + "/status", HttpMethod.PUT,
                Map.of("status", status), true, null, id);
        if (!status.equals(order.status())) throw invalid();
        return order;
    }
    public SalesOrderResponse reviewPayment(Long id, boolean approved, String note) {
        return reviewPayment(id, approved, note, null, null);
    }
    public SalesOrderResponse reviewPayment(Long id, boolean approved, String note,
            String fulfillmentType, String deliveryAddress) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("approved", approved);
        payload.put("verificationNote", note);
        if (fulfillmentType != null && !fulfillmentType.isBlank()) {
            payload.put("fulfillmentType", fulfillmentType);
            payload.put("deliveryAddress", "DELIVERY".equals(fulfillmentType) ? deliveryAddress : null);
        }
        SalesOrderResponse order = order("/order/" + requireId(id) + "/payment", HttpMethod.PUT,
                payload, true, null, id);
        if (!(approved ? "PAID" : "UNPAID").equals(order.paymentStatus())) throw invalid();
        return order;
    }
    public void deleteOrder(Long id) {
        Object value = data(restTemplate.exchange(baseUrl + "/order/deleteById/" + requireId(id),
                HttpMethod.DELETE, request(null, true, null),
                new ParameterizedTypeReference<ApiResponse<Object>>() { }));
        if (value != null) throw invalid();
    }

    public Options getOptions() {
        Options options = data(restTemplate.exchange(baseUrl + "/public/order/options", HttpMethod.GET,
                request(null, false, null), new ParameterizedTypeReference<ApiResponse<Options>>() { }));
        if (options == null || options.pickupFee() == null || options.pickupFee().signum() != 0
                || options.deliveryFee() == null || options.deliveryFee().signum() < 0
                || !"QRIS_MOCK".equals(options.paymentMethod())) throw invalid();
        return options;
    }
    public SalesOrderResponse checkout(Map<String, Object> payload) {
        return order("/public/order/add", HttpMethod.POST, payload, false, null, null);
    }
    public SalesOrderResponse findByToken(String token) {
        return order("/public/order/by-token", HttpMethod.GET, null, false, token, null);
    }
    public SalesOrderResponse getPublicOrder(Long id, String token) {
        return order("/public/order/" + requireId(id), HttpMethod.GET, null, false, token, id);
    }
    public SalesOrderResponse confirmPayment(Long id, String token, String reference) {
        return order("/public/order/" + requireId(id) + "/payment-confirmation", HttpMethod.POST,
                Map.of("paymentReference", reference), false, token, id);
    }

    private Map<String, Object> formPayload(AdminOrderForm form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("customerId", form.getCustomerId());
        payload.put("items", form.getItems().stream().filter(i -> i.getProductId() != null)
                .map(i -> Map.of("productId", i.getProductId(), "quantity", i.getQuantity())).toList());
        payload.put("notes", form.getNotes());
        payload.put("fulfillmentType", form.getFulfillmentType());
        payload.put("deliveryAddress", "DELIVERY".equals(form.getFulfillmentType()) ? form.getDeliveryAddress() : null);
        return payload;
    }

    private SalesOrderResponse order(String path, HttpMethod method, Object payload,
            boolean admin, String token, Long expectedId) {
        SalesOrderResponse order = data(restTemplate.exchange(baseUrl + path, method,
                request(payload, admin, token),
                new ParameterizedTypeReference<ApiResponse<SalesOrderResponse>>() { }));
        validate(order);
        if (expectedId != null && !expectedId.equals(order.id())) throw invalid();
        return order;
    }
    private HttpEntity<Object> request(Object payload, boolean admin, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (payload != null) headers.setContentType(MediaType.APPLICATION_JSON);
        if (admin) {
            if (internalKey == null || internalKey.length() < 32 || internalKey.length() > 256 || !internalKey.matches("[\\x21-\\x7E]+")) {
                throw new RestClientException("Atur PAWCARE_INTERNAL_KEY yang sama pada backend dan frontend.");
            }
            headers.set("X-PawCare-Admin-Key", internalKey);
        }
        if (token != null) {
            if (!token.matches("[0-9a-f]{64}")) throw new RestClientException("Sesi pesanan tidak valid.");
            headers.set("X-Order-Token", token);
        }
        return new HttpEntity<>(payload, headers);
    }
    private <T> T data(ResponseEntity<ApiResponse<T>> response) {
        ApiResponse<T> body = response.getBody();
        if (response.getStatusCode().value() != 200 || body == null || body.status() == null
                || !Integer.valueOf(200).equals(body.status().responseCode())) throw invalid();
        return body.data();
    }
    private void validate(SalesOrderResponse o) {
        if (o == null || o.id() == null || o.id() <= 0 || o.orderNumber() == null || o.orderNumber().isBlank()
                || o.customerId() == null || o.customerId() <= 0 || o.customerName() == null || o.customerPhone() == null
                || o.status() == null || !STATUSES.contains(o.status()) || o.paymentStatus() == null
                || !PAYMENTS.contains(o.paymentStatus()) || o.totalAmount() == null || o.totalAmount().signum() < 0
                || o.subtotalAmount() == null || o.subtotalAmount().signum() < 0
                || o.deliveryFee() == null || o.deliveryFee().signum() < 0 || o.items() == null || o.items().isEmpty()
                || o.subtotalAmount().add(o.deliveryFee()).compareTo(o.totalAmount()) != 0) throw invalid();
        BigDecimal subtotal = BigDecimal.ZERO;
        Set<Long> products = new HashSet<>();
        for (SalesOrderResponse.Item item : o.items()) {
            if (item == null || item.productId() == null || item.productId() <= 0 || !products.add(item.productId())
                    || item.productName() == null || item.quantity() == null || item.quantity() < 1
                    || item.unitPrice() == null || item.unitPrice().signum() <= 0 || item.subtotal() == null
                    || item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())).compareTo(item.subtotal()) != 0) throw invalid();
            subtotal = subtotal.add(item.subtotal());
        }
        if (subtotal.compareTo(o.subtotalAmount()) != 0) throw invalid();
    }
    private Long requireId(Long id) {
        if (id == null || id <= 0) throw new RestClientException("ID pesanan tidak valid.");
        return id;
    }
    private RestClientException invalid() { return new RestClientException("Respons pesanan dari backend tidak sesuai."); }
    public record Options(BigDecimal pickupFee, BigDecimal deliveryFee, String paymentMethod) { }
}