package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import com.budiluhur.petshop.backend.dto.PosOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderItemRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.entity.SalesOrder;
import com.budiluhur.petshop.backend.exception.OrderApiException;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.model.FulfillmentType;
import com.budiluhur.petshop.backend.repository.SalesOrderRepository;

/** Retry dengan token sama tidak menambah kas, pesanan atau pengurangan stok. */
@Service
public class OfflineOrderService {
    private final SalesOrderRepository orders;
    private final SalesOrderService service;
    private final TransactionTemplate transaction;

    public OfflineOrderService(SalesOrderRepository orders, SalesOrderService service,
            PlatformTransactionManager manager) {
        this.orders = orders; this.service = service; this.transaction = new TransactionTemplate(manager);
    }

    public SalesOrderResponse create(PosOrderRequest request) {
        if (request == null || request.checkoutToken() == null
                || !request.checkoutToken().matches("[0-9a-f]{64}")) {
            throw new ServiceException("Token transaksi kasir tidak valid. Muat ulang formulir.");
        }
        if (!"CASH".equals(request.paymentMethod()) && !"QRIS_MOCK".equals(request.paymentMethod())) {
            throw new ServiceException("Pilih pembayaran tunai atau QRIS simulasi.");
        }
        if (request.fulfillmentType() != null && request.fulfillmentType() != FulfillmentType.PICKUP) {
            throw new ServiceException("Transaksi kasir menggunakan penyerahan langsung di toko.");
        }
        if ("CASH".equals(request.paymentMethod()) && request.cashReceived() == null) {
            throw new ServiceException("Jumlah uang tunai yang diterima wajib diisi.");
        }
        if (request.customerId() == null || request.customerId() <= 0
                || request.items() == null || request.items().isEmpty()) {
            throw new ServiceException("Pelanggan dan rincian produk wajib diisi.");
        }
        String hash = hash("POS|" + request.checkoutToken());
        String fingerprint = fingerprint(request);
        try {
            return transaction.execute(status -> createOrReplay(request, hash, fingerprint));
        } catch (DataAccessException failure) {
            try {
                SalesOrderResponse result = transaction.execute(status -> {
                    SalesOrder order = orders.findByPublicTokenHashForUpdate(hash).orElse(null);
                    return order == null ? null : replay(order, fingerprint);
                });
                if (result != null) return result;
            } catch (OrderApiException known) { throw known; }
            catch (DataAccessException ignored) { }
            throw new OrderApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Hasil transaksi kasir belum dapat dipastikan. Periksa pesanan sebelum mengirim ulang.");
        }
    }

    private SalesOrderResponse createOrReplay(PosOrderRequest request, String hash, String fingerprint) {
        SalesOrder existing = orders.findByPublicTokenHashForUpdate(hash).orElse(null);
        if (existing != null) return replay(existing, fingerprint);
        SalesOrderRequest orderRequest = new SalesOrderRequest(request.customerId(), request.items(),
                request.notes(), FulfillmentType.PICKUP, null);
        SalesOrderResponse result = "CASH".equals(request.paymentMethod())
                ? service.addOfflineCashOrder(orderRequest, request.cashReceived()) : service.addOrder(orderRequest);
        SalesOrder order = orders.findById(result.id()).orElseThrow();
        order.setPublicTokenHash(hash); order.setRequestFingerprint(fingerprint);
        orders.saveAndFlush(order);
        return service.getOrderById(order.getId());
    }

    private SalesOrderResponse replay(SalesOrder order, String fingerprint) {
        if (order.isDeleted()) throw new OrderApiException(HttpStatus.GONE, "Transaksi kasir ini sudah dihapus.");
        if (!"OFFLINE".equals(order.getSalesChannel()) || !fingerprint.equals(order.getRequestFingerprint())) {
            throw new OrderApiException(HttpStatus.CONFLICT,
                    "Formulir ini sudah digunakan untuk transaksi lain. Periksa transaksi yang sudah tercatat.");
        }
        return service.getOrderById(order.getId());
    }

    private String fingerprint(PosOrderRequest request) {
        StringBuilder canonical = new StringBuilder();
        add(canonical, String.valueOf(request.customerId())); add(canonical, request.paymentMethod());
        BigDecimal cash = "CASH".equals(request.paymentMethod()) ? request.cashReceived() : null;
        add(canonical, cash == null ? null : cash.stripTrailingZeros().toPlainString());
        add(canonical, request.notes() == null ? null : request.notes().trim());
        Map<Long, Integer> items = new TreeMap<>();
        for (SalesOrderItemRequest item : request.items()) {
            if (item == null || item.productId() == null || item.productId() <= 0
                    || item.quantity() == null || item.quantity() < 1
                    || items.putIfAbsent(item.productId(), item.quantity()) != null) {
                throw new ServiceException("Rincian produk kasir tidak valid atau berulang.");
            }
        }
        items.forEach((id, quantity) -> add(canonical, id + ":" + quantity));
        return hash(canonical.toString());
    }
    private void add(StringBuilder builder, String value) {
        if (value == null) builder.append("-1:"); else builder.append(value.length()).append(':').append(value);
    }
    private String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}