package com.budiluhur.petshop.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.budiluhur.petshop.backend.dto.PaymentResponse;
import com.budiluhur.petshop.backend.entity.PaymentTransaction;
import com.budiluhur.petshop.backend.dto.SalesOrderItemRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.dto.SalesOrderStatusRequest;
import com.budiluhur.petshop.backend.dto.OrderPaymentReviewRequest;
import com.budiluhur.petshop.backend.model.FulfillmentType;
import com.budiluhur.petshop.backend.model.PaymentStatus;
import com.budiluhur.petshop.backend.entity.Customer;
import com.budiluhur.petshop.backend.entity.Product;
import com.budiluhur.petshop.backend.entity.SalesOrder;
import com.budiluhur.petshop.backend.entity.SalesOrderItem;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.model.OrderStatus;
import com.budiluhur.petshop.backend.repository.CustomerRepository;
import com.budiluhur.petshop.backend.repository.ProductRepository;
import com.budiluhur.petshop.backend.repository.SalesOrderItemRepository;
import com.budiluhur.petshop.backend.repository.SalesOrderRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

@Service
@Transactional(readOnly = true)
public class SalesOrderService {

    private static final BigDecimal MAX_ORDER_AMOUNT =
            new BigDecimal("99999999999999999.99");

    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderItemRepository salesOrderItemRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final OrderPolicy orderPolicy;
    private final PaymentLedgerService ledger;

    @PersistenceContext
    private EntityManager entityManager;

    public SalesOrderService(
            SalesOrderRepository salesOrderRepository,
            SalesOrderItemRepository salesOrderItemRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            OrderPolicy orderPolicy,
            PaymentLedgerService ledger) {

        this.salesOrderRepository = salesOrderRepository;
        this.salesOrderItemRepository = salesOrderItemRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderPolicy = orderPolicy;
        this.ledger = ledger;
    }

    public List<SalesOrderResponse> getAllOrders() {
        return salesOrderRepository
            .findAll(Sort.by(Sort.Direction.DESC, "id"))
            .stream()
            .filter(order -> !order.isDeleted())
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public SalesOrderResponse getOrderById(Long id) {
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction payment = ledger.findLocked("ORDER", id).orElse(null);
        if (payment != null) expireIfDue(order, payment);
        return toResponse(order);
    }

    @Transactional
    public SalesOrderResponse addOrder(SalesOrderRequest request) {
        return createOrder(request, "OFFLINE", true);
    }

    @Transactional
    public SalesOrderResponse addOnlineOrder(SalesOrderRequest request) {
        return createOrder(request, "ONLINE", true);
    }

    @Transactional
    public SalesOrderResponse addOfflineCashOrder(SalesOrderRequest request, BigDecimal cashReceived) {
        SalesOrderResponse created = createOrder(request, "OFFLINE", false);
        SalesOrder order = findOrderForUpdate(created.id());
        PaymentTransaction payment = ledger.recordCash("ORDER", order.getId(), order.getOrderNumber(),
                order.getCustomerNameSnapshot(), order.getTotalAmount(), cashReceived);
        applyPaid(order, payment);
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(payment.getPaidAt());
        salesOrderRepository.saveAndFlush(order);
        return toResponse(order);
    }

    private SalesOrderResponse createOrder(SalesOrderRequest request, String channel, boolean createQr) {
        Map<Long, Integer> quantities =
                validateAndPrepareItems(request);

        Customer customer =
                findActiveCustomer(request.customerId());

        SalesOrder order = new SalesOrder();

        order.setOrderNumber(
            "ORD-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
        );

        order.setCustomer(customer);
        order.setCustomerNameSnapshot(customer.getName());
        order.setCustomerPhoneSnapshot(customer.getPhone());
        order.setStatus(OrderStatus.PENDING);
        order.setNotes(trimOptional(request.notes()));
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setSalesChannel(channel);
        order.setPaymentMethod("QRIS_MOCK");
        configureFulfillment(order, request, false);

        List<SalesOrderItem> items = new ArrayList<>();

        BigDecimal totalAmount =
                new BigDecimal("0.00");

        // TreeMap mengurutkan ID produk dari yang terkecil.
        // Produk dikunci dengan urutan yang konsisten.
        for (Map.Entry<Long, Integer> entry
                : quantities.entrySet()) {

            Long productId = entry.getKey();
            int quantity = entry.getValue();

            Product product =
                    findActiveProductForUpdate(productId);

            if (quantity > product.getStock()) {
                throw new ServiceException(
                    "Stok produk '" + product.getName()
                    + "' tidak cukup. Stok tersedia: "
                    + product.getStock() + "."
                );
            }

            BigDecimal unitPrice = product.getPrice()
                .setScale(2, RoundingMode.UNNECESSARY);

            BigDecimal subtotal = unitPrice.multiply(
                BigDecimal.valueOf(quantity)
            );

            if (subtotal.compareTo(MAX_ORDER_AMOUNT) > 0) {
                throw new ServiceException(
                    "Subtotal produk '" + product.getName()
                    + "' melebihi batas nilai transaksi."
                );
            }

            totalAmount = totalAmount.add(subtotal);

            if (totalAmount.compareTo(MAX_ORDER_AMOUNT) > 0) {
                throw new ServiceException(
                    "Total pesanan melebihi batas nilai transaksi."
                );
            }

            SalesOrderItem item = new SalesOrderItem();

            item.setOrder(order);
            item.setProduct(product);
            item.setProductNameSnapshot(product.getName());
            item.setUnitPrice(unitPrice);
            item.setQuantity(quantity);
            item.setSubtotal(subtotal);

            items.add(item);
        }

        order.setTotalAmount(withDeliveryFee(totalAmount, order.getDeliveryFee()));

        // Seluruh produk sudah diperiksa sebelum stok diubah.
        for (SalesOrderItem item : items) {
            Product product = item.getProduct();

            product.setStock(
                product.getStock() - item.getQuantity()
            );
        }

        SalesOrder savedOrder =
                salesOrderRepository.saveAndFlush(order);

        List<SalesOrderItem> savedItems =
                salesOrderItemRepository.saveAllAndFlush(items);

        if (createQr) {
            PaymentTransaction payment = ledger.createPending("ORDER", savedOrder.getId(),
                    savedOrder.getOrderNumber(), savedOrder.getCustomerNameSnapshot(),
                    savedOrder.getTotalAmount(), channel, ledger.defaultDeadline());
            savedOrder.setPaymentReference(payment.getPaymentNumber());
        }
        return SalesOrderResponse.from(savedOrder, savedItems);
    }

    @Transactional
    public SalesOrderResponse updateOrder(
            Long id,
            SalesOrderRequest request) {

        Map<Long, Integer> quantities =
                validateAndPrepareItems(request);

        // Kunci pesanan sebelum membaca status dan rincian lama.
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction payment = ledger.findLocked("ORDER", id).orElse(null);
        if (payment != null && ledger.isDue(payment)) {
            expireIfDue(order, payment);
            return toResponse(order);
        }

        if (order.getStatus() != OrderStatus.PENDING
                || order.getPaymentStatus() != PaymentStatus.UNPAID) {
            throw new ServiceException(
                "Hanya pesanan PENDING dengan pembayaran UNPAID yang dapat diubah."
            );
        }

        if (order.getPublicTokenHash() != null
                && !"OFFLINE".equals(order.getSalesChannel())
                && !request.customerId().equals(order.getCustomer().getId())) {
            throw new ServiceException("Pelanggan pada checkout pengunjung tidak dapat diganti. "
                    + "Batalkan pesanan yang belum dibayar, lalu buat transaksi baru untuk pelanggan lain.");
        }

        List<SalesOrderItem> oldItems =
                salesOrderItemRepository
                    .findByOrder_IdOrderByIdAsc(order.getId());

        if (oldItems.isEmpty()) {
            throw new ServiceException(
                "Rincian pesanan tidak ditemukan."
            );
        }

        Map<Long, SalesOrderItem> oldItemsByProduct =
                new TreeMap<>();

        for (SalesOrderItem item : oldItems) {
            // Ambil ID saja. Data produk dibaca setelah dikunci.
            Long productId = item.getProduct().getId();
            Integer oldQuantity = item.getQuantity();

            if (productId == null || productId <= 0
                    || oldQuantity == null || oldQuantity < 1) {
                throw new ServiceException(
                    "Rincian produk pada pesanan tidak valid."
                );
            }

            if (oldItemsByProduct.putIfAbsent(productId, item) != null) {
                throw new ServiceException(
                    "Produk yang sama tercatat lebih dari "
                    + "satu kali pada rincian pesanan."
                );
            }
        }

        // Gabungkan produk lama dan produk baru, lalu urutkan ID-nya.
        TreeSet<Long> productIds = new TreeSet<>(oldItemsByProduct.keySet());
        productIds.addAll(quantities.keySet());

        Map<Long, Product> products = new TreeMap<>();

        for (Long productId : productIds) {
            Product product = productRepository
                .findByIdForUpdate(productId)
                .orElseThrow(() -> new ServiceException(
                    "Produk dengan ID " + productId + " tidak ditemukan."
                ));

            products.put(productId, product);
        }

        Map<Long, Integer> stocksAfterUpdate = new TreeMap<>();
        Map<Long, BigDecimal> unitPrices = new TreeMap<>();
        Map<Long, BigDecimal> subtotals = new TreeMap<>();
        BigDecimal totalAmount = new BigDecimal("0.00");

        // Hitung seluruh perubahan sebelum mengubah entity yang tersimpan.
        for (Long productId : productIds) {
            Product product = products.get(productId);
            SalesOrderItem oldItem = oldItemsByProduct.get(productId);

            int oldQuantity = oldItem == null ? 0 : oldItem.getQuantity();
            int newQuantity = quantities.getOrDefault(productId, 0);
            Integer currentStock = product.getStock();

            if (currentStock == null || currentStock < 0) {
                throw new ServiceException(
                    "Stok produk '" + product.getName() + "' tidak valid."
                );
            }

            // Produk nonaktif boleh dikurangi atau dihapus dari pesanan.
            if (newQuantity > oldQuantity
                    && !Boolean.TRUE.equals(product.getActive())) {
                throw new ServiceException(
                    "Produk '" + product.getName()
                    + "' sedang tidak aktif sehingga jumlahnya "
                    + "tidak dapat ditambah."
                );
            }

            long nextStock = (long) currentStock + oldQuantity - newQuantity;

            if (nextStock < 0) {
                throw new ServiceException(
                    "Stok produk '" + product.getName()
                    + "' tidak cukup. Jumlah maksimal untuk pesanan ini: "
                    + ((long) currentStock + oldQuantity) + "."
                );
            }

            if (nextStock > Integer.MAX_VALUE) {
                throw new ServiceException(
                    "Pengembalian stok produk '" + product.getName()
                    + "' melebihi batas penyimpanan."
                );
            }

            stocksAfterUpdate.put(productId, (int) nextStock);

            // Produk yang tidak dikirim lagi akan dihapus dari rincian.
            if (newQuantity == 0) {
                continue;
            }

            // Produk lama memakai harga pesanan; produk baru memakai harga master.
            BigDecimal unitPrice = oldItem == null
                ? product.getPrice()
                : oldItem.getUnitPrice();

            if (unitPrice == null || unitPrice.signum() <= 0) {
                throw new ServiceException(
                    "Harga produk pada pesanan tidak valid."
                );
            }

            unitPrice = unitPrice.setScale(2, RoundingMode.UNNECESSARY);
            BigDecimal subtotal = unitPrice.multiply(
                BigDecimal.valueOf(newQuantity)
            );

            if (subtotal.compareTo(MAX_ORDER_AMOUNT) > 0) {
                throw new ServiceException(
                    "Subtotal produk '" + product.getName()
                    + "' melebihi batas nilai transaksi."
                );
            }

            totalAmount = totalAmount.add(subtotal);

            if (totalAmount.compareTo(MAX_ORDER_AMOUNT) > 0) {
                throw new ServiceException(
                    "Total pesanan melebihi batas nilai transaksi."
                );
            }

            unitPrices.put(productId, unitPrice);
            subtotals.put(productId, subtotal);
        }

        // Snapshot pelanggan tetap jika pelanggan tidak diganti.
        Customer replacementCustomer = null;

        if (!request.customerId().equals(order.getCustomer().getId())) {
            replacementCustomer = findActiveCustomer(request.customerId());
        }

        // Seluruh pemeriksaan berhasil: terapkan perubahan dalam transaksi ini.
        for (Long productId : productIds) {
            products.get(productId).setStock(stocksAfterUpdate.get(productId));
        }

        List<SalesOrderItem> itemsToSave = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Long productId = entry.getKey();
            SalesOrderItem item = oldItemsByProduct.get(productId);

            if (item == null) {
                Product product = products.get(productId);
                item = new SalesOrderItem();
                item.setOrder(order);
                item.setProduct(product);
                item.setProductNameSnapshot(product.getName());
            }

            // Item lama tetap memakai ID dan nama snapshot sebelumnya.
            item.setUnitPrice(unitPrices.get(productId));
            item.setQuantity(entry.getValue());
            item.setSubtotal(subtotals.get(productId));
            itemsToSave.add(item);
        }

        List<SalesOrderItem> removedItems = oldItems.stream()
            .filter(item -> !quantities.containsKey(item.getProduct().getId()))
            .toList();

        if (replacementCustomer != null) {
            order.setCustomer(replacementCustomer);
            order.setCustomerNameSnapshot(replacementCustomer.getName());
            order.setCustomerPhoneSnapshot(replacementCustomer.getPhone());
        }

        configureFulfillment(order, request, true);
        order.setNotes(trimOptional(request.notes()));
        order.setTotalAmount(withDeliveryFee(totalAmount, order.getDeliveryFee()));
        if (payment != null) {
            ledger.updatePending(payment, order.getTotalAmount(), order.getCustomerNameSnapshot());
            order.setPaymentReference(payment.getPaymentNumber());
        }
        order.markUpdated();

        // Hapus hanya item yang hilang; item yang tetap ada tidak dibuat ulang.
        salesOrderItemRepository.deleteAll(removedItems);
        salesOrderItemRepository.saveAll(itemsToSave);

        SalesOrder savedOrder = salesOrderRepository.saveAndFlush(order);

        return toResponse(savedOrder);
    }

    @Transactional
    public SalesOrderResponse updateOrderStatus(
            Long id,
            SalesOrderStatusRequest request) {

        if (request == null || request.status() == null) {
            throw new ServiceException(
                "Status pesanan wajib diisi."
            );
        }

        // Kunci pesanan sebelum membaca dan mengubah statusnya.
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction payment = ledger.findLocked("ORDER", id).orElse(null);
        if (payment != null && ledger.isDue(payment)) {
            expireIfDue(order, payment);
            return toResponse(order);
        }

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = request.status();

        if (currentStatus == null) {
            throw new ServiceException(
                "Status pesanan tidak valid."
            );
        }

        // Permintaan ulang tidak mengubah stok atau timestamp.
        if (currentStatus == targetStatus) {
            return toResponse(order);
        }

        boolean allowed = switch (currentStatus) {
            case PENDING -> targetStatus == OrderStatus.READY
                    || targetStatus == OrderStatus.CANCELLED;
            case READY -> targetStatus == OrderStatus.CANCELLED
                    || (order.getFulfillmentType() == FulfillmentType.PICKUP
                        && targetStatus == OrderStatus.COMPLETED)
                    || (order.getFulfillmentType() == FulfillmentType.DELIVERY
                        && targetStatus == OrderStatus.SHIPPED);
            case SHIPPED -> targetStatus == OrderStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };

        if (targetStatus == OrderStatus.CANCELLED) {
            requireUnpaid(order);
        } else if (order.getPaymentStatus() != PaymentStatus.PAID) {
            throw new ServiceException("Pembayaran harus diverifikasi lunas sebelum pesanan diproses.");
        }
        if (targetStatus == OrderStatus.READY && order.getFulfillmentType() == null) {
            throw new ServiceException("Metode pengambilan pesanan belum tercatat.");
        }

        if (!allowed) {
            throw new ServiceException(
                "Status pesanan tidak dapat diubah dari "
                + currentStatus + " menjadi "
                + targetStatus + "."
            );
        }

        if (targetStatus == OrderStatus.CANCELLED) {
            restoreOrderStock(order);
            if (payment != null) ledger.markCancelled(payment);
            order.setPaymentStatus(PaymentStatus.CANCELLED);
        }

        if (targetStatus == OrderStatus.COMPLETED) {
            order.setCompletedAt(
                LocalDateTime.now(
                    ZoneId.of("Asia/Jakarta")
                )
            );
        }

        order.setStatus(targetStatus);

        SalesOrder savedOrder =
                salesOrderRepository.saveAndFlush(order);

        return toResponse(savedOrder);
    }

    @Transactional
    public void deleteOrder(Long id) {
        // Kunci pesanan agar delete, update, dan cancel tidak berjalan bersamaan.
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction payment = ledger.findLocked("ORDER", id).orElse(null);
        if (payment != null) expireIfDue(order, payment);
        OrderStatus currentStatus = order.getStatus();

        requireUnpaid(order);

        if (currentStatus == OrderStatus.READY || currentStatus == OrderStatus.SHIPPED) {
            throw new ServiceException(
                "Pesanan berstatus READY harus dibatalkan "
                + "terlebih dahulu sebelum dihapus."
            );
        }

        if (currentStatus == OrderStatus.COMPLETED) {
            throw new ServiceException(
                "Pesanan berstatus COMPLETED tidak dapat dihapus "
                + "karena merupakan riwayat transaksi."
            );
        }

        if (currentStatus != OrderStatus.PENDING
                && currentStatus != OrderStatus.CANCELLED) {
            throw new ServiceException(
                "Status pesanan tidak valid untuk penghapusan."
            );
        }

        List<SalesOrderItem> items = salesOrderItemRepository
            .findByOrder_IdOrderByIdAsc(order.getId());

        // Pesanan CANCELLED sudah mengembalikan stok saat dibatalkan.
        if (currentStatus == OrderStatus.PENDING) {
            restoreOrderStock(order);
        }

        if (payment != null) ledger.markCancelled(payment);
        order.setStatus(OrderStatus.CANCELLED);
        if (order.getPaymentStatus() != PaymentStatus.EXPIRED) order.setPaymentStatus(PaymentStatus.CANCELLED);

        // Hapus rincian sebelum header agar relasi foreign key tetap valid.
        salesOrderItemRepository.deleteAll(items);
        salesOrderItemRepository.flush();

        // Soft-delete header menjaga token checkout tetap unik pada retry.
        order.setDeleted(true);
        order.markUpdated();
        salesOrderRepository.saveAndFlush(order);
    }

    private Map<Long, Integer> validateAndPrepareItems(
            SalesOrderRequest request) {

        if (request == null) {
            throw new ServiceException(
                "Data pesanan wajib diisi."
            );
        }

        if (request.customerId() == null
                || request.customerId() <= 0) {
            throw new ServiceException(
                "ID pelanggan harus lebih dari 0."
            );
        }

        if (request.items() == null
                || request.items().isEmpty()) {
            throw new ServiceException(
                "Pesanan harus memiliki minimal satu produk."
            );
        }

        if (request.notes() != null
                && request.notes().length() > 1000) {
            throw new ServiceException(
                "Catatan maksimal 1000 karakter."
            );
        }

        Map<Long, Integer> quantities = new TreeMap<>();

        for (SalesOrderItemRequest item : request.items()) {
            if (item == null) {
                throw new ServiceException(
                    "Rincian produk tidak boleh null."
                );
            }

            Long productId = item.productId();
            Integer quantity = item.quantity();

            if (productId == null || productId <= 0) {
                throw new ServiceException(
                    "ID produk harus lebih dari 0."
                );
            }

            if (quantity == null || quantity < 1) {
                throw new ServiceException(
                    "Jumlah produk minimal 1."
                );
            }

            Integer previousQuantity =
                    quantities.putIfAbsent(
                        productId,
                        quantity
                    );

            if (previousQuantity != null) {
                throw new ServiceException(
                    "Produk dengan ID " + productId
                    + " muncul lebih dari satu kali. "
                    + "Gabungkan jumlahnya dalam satu rincian."
                );
            }
        }

        return quantities;
    }

    private Customer findActiveCustomer(Long id) {
        Customer customer = customerRepository.findById(id)
            .orElseThrow(() -> new ServiceException(
                "Pelanggan dengan ID " + id
                + " tidak ditemukan."
            ));

        if (!Boolean.TRUE.equals(customer.getActive())) {
            throw new ServiceException(
                "Pelanggan dengan ID " + id
                + " sedang tidak aktif."
            );
        }

        return customer;
    }

    private Product findActiveProductForUpdate(Long id) {
        Product product = productRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ServiceException(
                "Produk dengan ID " + id
                + " tidak ditemukan."
            ));

        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new ServiceException(
                "Produk '" + product.getName()
                + "' sedang tidak aktif."
            );
        }

        if (product.getStock() == null
                || product.getStock() < 0) {
            throw new ServiceException(
                "Stok produk '" + product.getName()
                + "' tidak valid."
            );
        }

        if (product.getPrice() == null
                || product.getPrice().signum() <= 0) {
            throw new ServiceException(
                "Harga produk '" + product.getName()
                + "' tidak valid."
            );
        }

        return product;
    }

    private SalesOrder findOrder(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                "ID pesanan harus lebih dari 0."
            );
        }

        return salesOrderRepository.findById(id)
            .filter(order -> !order.isDeleted())
            .orElseThrow(() -> new ServiceException(
                "Pesanan dengan ID " + id
                + " tidak ditemukan."
            ));
    }

    private SalesOrder findOrderForUpdate(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                "ID pesanan harus lebih dari 0."
            );
        }

        SalesOrder order = salesOrderRepository.findByIdForUpdate(id)
            .filter(candidate -> !candidate.isDeleted())
            .orElseThrow(() -> new ServiceException(
                "Pesanan dengan ID " + id
                + " tidak ditemukan."
            ));
        // OSIV dapat membawa entity yang dibaca sebelum transaksi ini mendapat lock.
        // Refresh setelah lock memastikan status yang digunakan adalah status terbaru.
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        if (order.isDeleted()) throw new ServiceException("Pesanan tidak ditemukan.");
        return order;
    }

    private void restoreOrderStock(SalesOrder order) {
        List<SalesOrderItem> items =
                salesOrderItemRepository
                    .findByOrder_IdOrderByIdAsc(
                        order.getId()
                    );

        if (items.isEmpty()) {
            throw new ServiceException(
                "Rincian pesanan tidak ditemukan."
            );
        }

        // Susun ID produk dari yang terkecil.
        Map<Long, Integer> quantities = new TreeMap<>();

        for (SalesOrderItem item : items) {
            Long productId = item.getProduct().getId();
            Integer quantity = item.getQuantity();

            if (productId == null
                    || productId <= 0
                    || quantity == null
                    || quantity < 1) {

                throw new ServiceException(
                    "Rincian produk pada pesanan tidak valid."
                );
            }

            Integer previousQuantity =
                    quantities.putIfAbsent(
                        productId,
                        quantity
                    );

            if (previousQuantity != null) {
                throw new ServiceException(
                    "Produk yang sama tercatat lebih dari "
                    + "satu kali pada rincian pesanan."
                );
            }
        }

        Map<Product, Integer> restoredStocks =
                new LinkedHashMap<>();

        // Periksa seluruh hasil pengembalian stok terlebih dahulu.
        for (Map.Entry<Long, Integer> entry
                : quantities.entrySet()) {

            Long productId = entry.getKey();
            Integer quantity = entry.getValue();

            Product product =
                    productRepository.findByIdForUpdate(productId)
                        .orElseThrow(() -> new ServiceException(
                            "Produk dengan ID " + productId
                            + " tidak ditemukan."
                        ));

            Integer currentStock = product.getStock();

            if (currentStock == null || currentStock < 0) {
                throw new ServiceException(
                    "Stok produk '" + product.getName()
                    + "' tidak valid."
                );
            }

            long restoredStock =
                    (long) currentStock + quantity;

            if (restoredStock > Integer.MAX_VALUE) {
                throw new ServiceException(
                    "Pengembalian stok produk '"
                    + product.getName()
                    + "' melebihi batas penyimpanan."
                );
            }

            restoredStocks.put(
                product,
                (int) restoredStock
            );
        }

        // Terapkan setelah seluruh perhitungan valid.
        for (Map.Entry<Product, Integer> entry
                : restoredStocks.entrySet()) {

            entry.getKey().setStock(entry.getValue());
        }
    }

    private SalesOrderResponse toResponse(
            SalesOrder order) {

        List<SalesOrderItem> items =
                salesOrderItemRepository
                    .findByOrder_IdOrderByIdAsc(
                        order.getId()
                    );

        return SalesOrderResponse.from(order, items);
    }

    @Transactional
    public SalesOrderResponse confirmPayment(Long id, String reference) {
        SalesOrder order = findOrderForUpdate(id);
        if (ledger.findLocked("ORDER", id).isPresent()) {
            throw new ServiceException("Gunakan halaman QR pembayaran untuk transaksi ini.");
        }
        String cleanReference = reference == null ? "" : reference.trim();
        if (cleanReference.length() < 3 || cleanReference.length() > 100) {
            throw new ServiceException("Referensi pembayaran harus 3-100 karakter.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ServiceException("Pesanan dibatalkan tidak menerima konfirmasi pembayaran.");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            return toResponse(order);
        }
        if (order.getPaymentStatus() == PaymentStatus.PENDING_VERIFICATION) {
            if (!cleanReference.equals(order.getPaymentReference())) {
                throw new ServiceException("Konfirmasi sebelumnya sedang diperiksa admin.");
            }
            return toResponse(order);
        }
        order.setPaymentReference(cleanReference);
        order.setPaymentStatus(PaymentStatus.PENDING_VERIFICATION);
        order.setPaymentReviewNote(null);
        order.markUpdated();
        return toResponse(salesOrderRepository.saveAndFlush(order));
    }

    @Transactional
    public SalesOrderResponse reviewPayment(Long id, OrderPaymentReviewRequest request) {
        if (request == null || request.approved() == null) {
            throw new ServiceException("Hasil verifikasi wajib dipilih.");
        }
        String note = request.verificationNote() == null ? "" : request.verificationNote().trim();
        if (note.length() < 3 || note.length() > 500) {
            throw new ServiceException("Catatan verifikasi harus 3-500 karakter.");
        }
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction managed = ledger.findLocked("ORDER", id).orElse(null);
        if (managed != null && !"LEGACY_MANUAL".equals(managed.getMethod())) {
            throw new ServiceException("Pembayaran ini diproses melalui QR atau kasir; verifikasi manual tidak tersedia.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ServiceException("Pembayaran pesanan dibatalkan tidak dapat diubah.");
        }
        boolean fulfillmentCompleted = completeLegacyFulfillment(order, request);
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            if (request.approved()) {
                if (fulfillmentCompleted) {
                    order.markUpdated();
                    salesOrderRepository.saveAndFlush(order);
                }
                return toResponse(order);
            }
            throw new ServiceException("Pembayaran lunas tidak dapat dibatalkan tanpa alur pengembalian dana.");
        }
        order.setPaymentReviewNote(note);
        order.setPaymentStatus(request.approved() ? PaymentStatus.PAID : PaymentStatus.UNPAID);
        order.setPaidAt(request.approved() ? ledger.now() : null);
        if (request.approved()) {
            PaymentTransaction payment = ledger.recordLegacyPaid("ORDER", order.getId(),
                    order.getOrderNumber(), order.getCustomerNameSnapshot(), order.getTotalAmount(), order.getPaidAt());
            order.setPaymentMethod(payment.getMethod());
            order.setPaymentReference(payment.getPaymentNumber());
        }
        order.markUpdated();
        return toResponse(salesOrderRepository.saveAndFlush(order));
    }

    private boolean completeLegacyFulfillment(
            SalesOrder order, OrderPaymentReviewRequest request) {
        boolean active = order.getStatus() == OrderStatus.PENDING
                || order.getStatus() == OrderStatus.READY
                || order.getStatus() == OrderStatus.SHIPPED;
        if (!request.approved() || order.getFulfillmentType() != null || !active) {
            return false;
        }
        FulfillmentType type = request.fulfillmentType();
        if (type == null) {
            throw new ServiceException("Metode pengambilan pesanan lama belum tercatat. "
                    + "Pilih ambil di toko atau diantar sebelum memverifikasi pembayaran.");
        }
        if (order.getStatus() == OrderStatus.SHIPPED && type != FulfillmentType.DELIVERY) {
            throw new ServiceException("Pesanan yang sudah dikirim harus menggunakan metode diantar.");
        }
        String address = type == FulfillmentType.DELIVERY
                ? orderPolicy.deliveryAddress(request.deliveryAddress()) : null;
        order.setFulfillmentType(type);
        order.setDeliveryAddress(address);
        // Lengkapi metadata lama tanpa menghitung ulang total, ongkir, stok, atau paidAt.
        return true;
    }

    private void requireUnpaid(SalesOrder order) {
        if (order.getPaymentStatus() != PaymentStatus.UNPAID
                && order.getPaymentStatus() != PaymentStatus.EXPIRED
                && order.getPaymentStatus() != PaymentStatus.CANCELLED) {
            throw new ServiceException("Pesanan hanya dapat dibatalkan atau dihapus saat belum dibayar. "
                    + "Pembayaran lunas memerlukan alur pengembalian dana.");
        }
    }

    private void configureFulfillment(SalesOrder order, SalesOrderRequest request, boolean updating) {
        FulfillmentType type = request.fulfillmentType() == null
                ? FulfillmentType.PICKUP : request.fulfillmentType();
        String address = type == FulfillmentType.DELIVERY
                ? orderPolicy.deliveryAddress(request.deliveryAddress()) : null;
        BigDecimal fee = type == FulfillmentType.PICKUP ? new BigDecimal("0.00")
                : updating && order.getFulfillmentType() == FulfillmentType.DELIVERY
                    ? order.getDeliveryFee() : orderPolicy.deliveryFee();
        order.setFulfillmentType(type);
        order.setDeliveryAddress(address);
        order.setDeliveryFee(fee);
    }

    private BigDecimal withDeliveryFee(BigDecimal subtotal, BigDecimal fee) {
        BigDecimal total = subtotal.add(fee);
        if (total.compareTo(MAX_ORDER_AMOUNT) > 0) {
            throw new ServiceException("Total pesanan beserta ongkir melebihi batas nilai transaksi.");
        }
        return total.setScale(2, RoundingMode.UNNECESSARY);
    }


    @Transactional
    public PaymentResponse paymentForAdmin(Long id) {
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction payment = ensurePayment(order);
        expireIfDue(order, payment);
        return ledger.response(payment, true);
    }

    @Transactional
    public PaymentResponse payMock(Long id, String paymentNumber) {
        SalesOrder order = findOrderForUpdate(id);
        PaymentTransaction payment = ensurePayment(order);
        expireIfDue(order, payment);
        if ("EXPIRED".equals(payment.getStatus()) || "CANCELLED".equals(payment.getStatus())) {
            return ledger.response(payment, false);
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            ledger.markCancelled(payment);
            return ledger.response(payment, false);
        }
        if (payment.getAmount().compareTo(order.getTotalAmount()) != 0) {
            throw new ServiceException("Total pembayaran tidak sesuai pesanan. Muat ulang transaksi.");
        }
        if (!ledger.markPaid(payment, paymentNumber)) {
            expireIfDue(order, payment);
            return ledger.response(payment, false);
        }
        applyPaid(order, payment);
        salesOrderRepository.saveAndFlush(order);
        return ledger.response(payment, false);
    }

    @Transactional
    public PaymentResponse expirePayment(Long id) {
        // Header yang dihapus tetap ada untuk melindungi idempotensi checkout.
        SalesOrder order = salesOrderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ServiceException("Pesanan tidak ditemukan."));
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        PaymentTransaction payment = ledger.requireLocked("ORDER", id);
        expireIfDue(order, payment);
        return ledger.response(payment, false);
    }

    private PaymentTransaction ensurePayment(SalesOrder order) {
        PaymentTransaction payment = ledger.findLocked("ORDER", order.getId()).orElse(null);
        if (payment != null) return payment;
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            return ledger.recordLegacyPaid("ORDER", order.getId(), order.getOrderNumber(),
                    order.getCustomerNameSnapshot(), order.getTotalAmount(), order.getPaidAt());
        }
        if (order.getStatus() == OrderStatus.PENDING && order.getPaymentStatus() == PaymentStatus.UNPAID) {
            payment = ledger.createPending("ORDER", order.getId(), order.getOrderNumber(),
                    order.getCustomerNameSnapshot(), order.getTotalAmount(), order.getSalesChannel(), ledger.defaultDeadline());
            order.setPaymentMethod("QRIS_MOCK"); order.setPaymentReference(payment.getPaymentNumber());
            return payment;
        }
        throw new ServiceException("Pembayaran transaksi lama belum tersedia untuk proses QR.");
    }

    private void expireIfDue(SalesOrder order, PaymentTransaction payment) {
        if (!ledger.isDue(payment)) return;
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ServiceException("Status pembayaran perlu diperiksa admin.");
        }
        if (!order.isDeleted() && order.getStatus() == OrderStatus.PENDING) restoreOrderStock(order);
        ledger.markExpired(payment);
        order.setStatus(OrderStatus.CANCELLED);
        order.setPaymentStatus(PaymentStatus.EXPIRED);
        order.markUpdated();
        salesOrderRepository.saveAndFlush(order);
    }

    private void applyPaid(SalesOrder order, PaymentTransaction payment) {
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentMethod(payment.getMethod());
        order.setPaymentReference(payment.getPaymentNumber());
        order.setPaidAt(payment.getPaidAt());
        order.setPaymentReviewNote(null);
        order.markUpdated();
    }

    private String trimOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}