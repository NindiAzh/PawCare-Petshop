package com.budiluhur.petshop.frontend.process;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.budiluhur.petshop.frontend.model.CartSession;
import com.budiluhur.petshop.frontend.model.ProductResponse;

@Service
public class CartProcess {

    private final ProductProcess productProcess;

    public CartProcess(ProductProcess productProcess) {
        this.productProcess = productProcess;
    }

    public View read(CartSession cart) {

        Map<Long, ProductResponse> products = new HashMap<>();

        if (!cart.getQuantities().isEmpty()) {

            productProcess.getAllProducts().forEach(
                product -> products.put(
                    product.getId(),
                    product
                )
            );
        }

        List<Line> lines = new ArrayList<>();

        BigDecimal total = BigDecimal.ZERO;

        boolean blocked = false;

        int count = 0;

        for (Map.Entry<Long, Integer> entry
                : cart.getQuantities().entrySet()) {

            ProductResponse product =
                    products.get(entry.getKey());

            boolean available =
                    product != null
                    && Boolean.TRUE.equals(product.getActive())
                    && product.getPrice().signum() > 0
                    && product.getStock() >= entry.getValue();

            BigDecimal price = product == null
                    ? BigDecimal.ZERO
                    : product.getPrice();

            BigDecimal subtotal = price.multiply(
                BigDecimal.valueOf(entry.getValue())
            );

            lines.add(
                new Line(
                    entry.getKey(),
                    product == null
                        ? "Produk tidak tersedia"
                        : product.getName(),
                    product == null
                        ? ""
                        : product.getSku(),
                    product == null
                        ? null
                        : product.getImageUrl(),
                    price,
                    entry.getValue(),
                    subtotal,
                    available,
                    product == null
                        ? 0
                        : product.getStock()
                )
            );

            total = total.add(subtotal);

            count += entry.getValue();

            blocked |= !available;
        }

        return new View(
            List.copyOf(lines),
            total,
            count,
            blocked
        );
    }

    public record View(
            List<Line> lines,
            BigDecimal subtotal,
            int count,
            boolean blocked) {
    }

    public record Line(
            Long productId,
            String name,
            String sku,
            String imageUrl,
            BigDecimal unitPrice,
            Integer quantity,
            BigDecimal subtotal,
            boolean available,
            Integer stock) {

        public Long getProductId() {
            return productId;
        }

        public String getName() {
            return name;
        }

        public String getSku() {
            return sku;
        }

        public String getImageUrl() {
            return imageUrl;
        }

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public BigDecimal getSubtotal() {
            return subtotal;
        }

        public boolean isAvailable() {
            return available;
        }

        public Integer getStock() {
            return stock;
        }
    }
}