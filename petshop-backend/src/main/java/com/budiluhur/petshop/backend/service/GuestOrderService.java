package com.budiluhur.petshop.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.budiluhur.petshop.backend.dto.GuestOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderItemRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.entity.Customer;
import com.budiluhur.petshop.backend.entity.SalesOrder;
import com.budiluhur.petshop.backend.exception.OrderApiException;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.model.FulfillmentType;
import com.budiluhur.petshop.backend.repository.CustomerRepository;
import com.budiluhur.petshop.backend.repository.SalesOrderRepository;

@Service
public class GuestOrderService {

    private final CustomerRepository customers;
    private final SalesOrderRepository orders;
    private final SalesOrderService salesOrderService;
    private final OrderPolicy policy;
    private final TransactionTemplate transaction;

    public GuestOrderService(CustomerRepository customers, SalesOrderRepository orders,
            SalesOrderService salesOrderService, OrderPolicy policy,
            PlatformTransactionManager transactionManager) {
        this.customers = customers;
        this.orders = orders;
        this.salesOrderService = salesOrderService;
        this.policy = policy;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    // TransactionTemplate selesai/rollback sebelum penanganan benturan token.
    public SalesOrderResponse addGuestOrder(GuestOrderRequest request) {
        Normalized data = normalize(request);
        try {
            return transaction.execute(status -> createOrReplay(data));
        } catch (DataAccessException ex) {
            try {
                SalesOrderResponse existing = transaction.execute(status -> {
                    SalesOrder order = orders.findByPublicTokenHashForUpdate(data.tokenHash()).orElse(null);
                    return order == null ? null : replay(order, data.fingerprint());
                });
                if (existing != null) return existing;
            } catch (OrderApiException known) {
                throw known;
            } catch (DataAccessException ignored) {
                // Tidak mencoba mutasi ulang ketika penyimpanan belum dapat dipastikan.
            }
            throw new OrderApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Hasil checkout belum dapat dipastikan. Periksa pesanan dengan token yang sama sebelum mencoba lagi.");
        }
    }

    private SalesOrderResponse createOrReplay(Normalized data) {
        SalesOrder existing = orders.findByPublicTokenHashForUpdate(data.tokenHash()).orElse(null);
        if (existing != null) return replay(existing, data.fingerprint());

        Customer customer = customers.findByPhone(data.phone()).orElse(null);
        if (customer == null) {
            customer = new Customer();
            customer.setName(data.name());
            customer.setPhone(data.phone());
            customer.setEmail(null);
            customer.setActive(true);
            customer = customers.saveAndFlush(customer);
        } else if (!Boolean.TRUE.equals(customer.getActive()) || customer.getName() == null
                || !customer.getName().trim().equalsIgnoreCase(data.name())) {
            throw new ServiceException("Pesanan belum dapat dibuat dengan data pelanggan tersebut. "
                    + "Periksa nama dan nomor telepon atau hubungi admin.");
        }

        SalesOrderResponse created = salesOrderService.addOnlineOrder(new SalesOrderRequest(
                customer.getId(), data.items(), data.notes(), data.type(), data.address()));
        SalesOrder order = orders.findById(created.id()).orElseThrow();
        order.setPublicTokenHash(data.tokenHash());
        order.setRequestFingerprint(data.fingerprint());
        orders.saveAndFlush(order);
        return salesOrderService.getOrderById(order.getId());
    }

    private SalesOrderResponse replay(SalesOrder order, String fingerprint) {
        requireNotDeleted(order);
        if (!fingerprint.equals(order.getRequestFingerprint())) {
            throw new OrderApiException(HttpStatus.CONFLICT,
                    "Token checkout sudah dipakai untuk pesanan lain. Buka hasil pesanan yang sudah tercatat.");
        }
        return salesOrderService.getOrderById(order.getId());
    }

    @Transactional
    public SalesOrderResponse getByToken(String token) {
        SalesOrder order = owned(token, null, true);
        return salesOrderService.getOrderById(order.getId());
    }

    @Transactional
    public SalesOrderResponse getById(Long id, String token) {
        SalesOrder order = owned(token, id, true);
        return salesOrderService.getOrderById(order.getId());
    }

    @Transactional
    public SalesOrderResponse confirmPayment(Long id, String token, String reference) {
        SalesOrder order = owned(token, id, true);
        return salesOrderService.confirmPayment(order.getId(), reference);
    }

    @Transactional(readOnly = true)
    public void assertOwned(Long id, String token) {
        owned(token, id, false);
    }

    private SalesOrder owned(String token, Long id, boolean lock) {
        String hash = tokenHash(token, false);
        SalesOrder order = (lock ? orders.findByPublicTokenHashForUpdate(hash)
                : orders.findByPublicTokenHash(hash)).orElseThrow(this::notFound);
        if (id != null && !id.equals(order.getId())) throw notFound();
        requireNotDeleted(order);
        return order;
    }

    private void requireNotDeleted(SalesOrder order) {
        if (order.isDeleted()) {
            throw new OrderApiException(HttpStatus.GONE,
                    "Pesanan ini sudah dihapus. Checkout lama tidak akan dibuat ulang.");
        }
    }

    private OrderApiException notFound() {
        return new OrderApiException(HttpStatus.NOT_FOUND,
                "Pesanan tidak ditemukan untuk sesi ini.");
    }

    private Normalized normalize(GuestOrderRequest request) {
        if (request == null) throw new ServiceException("Data checkout wajib diisi.");
        String hash = tokenHash(request.checkoutToken(), true);
        String name = normalizeName(request.customerName());
        String phone = normalizePhone(request.customerPhone());
        if (request.fulfillmentType() == null) {
            throw new ServiceException("Pilih ambil di toko atau diantar.");
        }
        String address = request.fulfillmentType() == FulfillmentType.DELIVERY
                ? policy.deliveryAddress(request.deliveryAddress()) : null;
        if (request.notes() != null && request.notes().length() > 1000) {
            throw new ServiceException("Catatan maksimal 1000 karakter.");
        }
        String notes = request.notes() == null || request.notes().isBlank()
                ? null : request.notes().trim();
        if (request.items() == null || request.items().isEmpty()) {
            throw new ServiceException("Keranjang kosong.");
        }
        Map<Long, Integer> items = new TreeMap<>();
        for (SalesOrderItemRequest item : request.items()) {
            if (item == null || item.productId() == null || item.productId() <= 0
                    || item.quantity() == null || item.quantity() < 1) {
                throw new ServiceException("Rincian produk tidak valid.");
            }
            if (items.putIfAbsent(item.productId(), item.quantity()) != null) {
                throw new ServiceException("Gabungkan jumlah produk yang sama dalam satu rincian.");
            }
        }
        StringBuilder canonical = new StringBuilder();
        append(canonical, name.toLowerCase(Locale.ROOT));
        append(canonical, phone);
        append(canonical, request.fulfillmentType().name());
        append(canonical, address);
        append(canonical, notes);
        items.forEach((id, quantity) -> append(canonical, id + ":" + quantity));
        List<SalesOrderItemRequest> sorted = items.entrySet().stream()
                .map(e -> new SalesOrderItemRequest(e.getKey(), e.getValue())).toList();
        return new Normalized(hash, sha256(canonical.toString()), name, phone,
                sorted, notes, request.fulfillmentType(), address);
    }

    private void append(StringBuilder builder, String value) {
        if (value == null) builder.append("-1:");
        else builder.append(value.length()).append(':').append(value);
    }

    private String tokenHash(String token, boolean creating) {
        if (token == null || !token.matches("[0-9a-f]{64}")) {
            if (creating) throw new ServiceException("Token checkout tidak valid. Muat ulang formulir checkout.");
            throw notFound();
        }
        return sha256(token);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 tidak tersedia.", ex);
        }
    }

    private String normalizeName(String value) {
        if (value == null || value.isBlank()) throw new ServiceException("Nama pelanggan wajib diisi.");
        if (value.length() > 150) throw new ServiceException("Nama pelanggan maksimal 150 karakter.");
        return value.trim();
    }

    private String normalizePhone(String value) {
        if (value == null || value.isBlank()) throw new ServiceException("Nomor telepon wajib diisi.");
        if (value.length() > 30) throw new ServiceException("Nomor telepon maksimal 30 karakter.");
        String phone = value.trim();
        if (!phone.matches("[+0-9 ()-]+")) throw new ServiceException("Format nomor telepon tidak valid.");
        phone = phone.replaceAll("[ ()-]", "");
        if (!phone.matches("\\+?[0-9]+")) throw new ServiceException("Format nomor telepon tidak valid.");
        if (phone.startsWith("+")) phone = phone.substring(1);
        else if (phone.startsWith("00")) throw new ServiceException("Gunakan tanda + untuk nomor internasional.");
        else if (phone.startsWith("0")) phone = "62" + phone.substring(1);
        if (phone.startsWith("620") || !phone.matches("[1-9][0-9]{7,14}")) {
            throw new ServiceException("Nomor telepon harus 8-15 digit; setelah kode 62 jangan memakai awalan 0.");
        }
        return phone;
    }

    private record Normalized(String tokenHash, String fingerprint, String name,
            String phone, List<SalesOrderItemRequest> items, String notes,
            FulfillmentType type, String address) { }
}