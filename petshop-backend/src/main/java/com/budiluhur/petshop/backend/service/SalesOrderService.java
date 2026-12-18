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

import com.budiluhur.petshop.backend.dto.SalesOrderItemRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderRequest;
import com.budiluhur.petshop.backend.dto.SalesOrderResponse;
import com.budiluhur.petshop.backend.dto.SalesOrderStatusRequest;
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

@Service
@Transactional(readOnly = true)
public class SalesOrderService {

    private static final BigDecimal MAX_ORDER_AMOUNT =
            new BigDecimal("99999999999999999.99");

    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderItemRepository salesOrderItemRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;

    public SalesOrderService(
            SalesOrderRepository salesOrderRepository,
            SalesOrderItemRepository salesOrderItemRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository) {

        this.salesOrderRepository = salesOrderRepository;
        this.salesOrderItemRepository = salesOrderItemRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
    }

    public List<SalesOrderResponse> getAllOrders() {
        return salesOrderRepository
            .findAll(Sort.by(Sort.Direction.DESC, "id"))
            .stream()
            .map(this::toResponse)
            .toList();
    }

    public SalesOrderResponse getOrderById(Long id) {
        SalesOrder order = findOrder(id);

        return toResponse(order);
    }

    @Transactional
    public SalesOrderResponse addOrder(
            SalesOrderRequest request) {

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

        order.setTotalAmount(totalAmount);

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

        return SalesOrderResponse.from(
            savedOrder,
            savedItems
        );
    }

    @Transactional
    public SalesOrderResponse updateOrder(
            Long id,
            SalesOrderRequest request) {

        Map<Long, Integer> quantities =
                validateAndPrepareItems(request);

        // Kunci pesanan sebelum membaca status dan rincian lama.
        SalesOrder order = findOrderForUpdate(id);

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ServiceException(
                "Hanya pesanan berstatus PENDING yang dapat diubah."
            );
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

        order.setNotes(trimOptional(request.notes()));
        order.setTotalAmount(totalAmount);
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
            case PENDING ->
                targetStatus == OrderStatus.READY
                || targetStatus == OrderStatus.CANCELLED;

            case READY ->
                targetStatus == OrderStatus.COMPLETED
                || targetStatus == OrderStatus.CANCELLED;

            case COMPLETED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new ServiceException(
                "Status pesanan tidak dapat diubah dari "
                + currentStatus + " menjadi "
                + targetStatus + "."
            );
        }

        if (targetStatus == OrderStatus.CANCELLED) {
            restoreOrderStock(order);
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
        OrderStatus currentStatus = order.getStatus();

        if (currentStatus == OrderStatus.READY) {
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

        // Hapus rincian sebelum header agar relasi foreign key tetap valid.
        salesOrderItemRepository.deleteAll(items);
        salesOrderItemRepository.flush();

        salesOrderRepository.delete(order);
        salesOrderRepository.flush();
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

        return salesOrderRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ServiceException(
                "Pesanan dengan ID " + id
                + " tidak ditemukan."
            ));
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

    private String trimOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}

