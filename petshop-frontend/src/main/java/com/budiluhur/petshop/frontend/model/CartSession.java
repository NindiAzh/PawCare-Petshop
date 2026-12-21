package com.budiluhur.petshop.frontend.model;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpSession;

public class CartSession implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final String SESSION_KEY = "pawcare.cart";

    private final Map<Long, Integer> quantities =
            new LinkedHashMap<>();

    private final Map<Long, OrderAccess> orders =
            new LinkedHashMap<>();

    private Attempt pending;

    private Long lastOrderId;

    public static CartSession get(HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(SESSION_KEY)
                    instanceof CartSession)) {

                session.setAttribute(
                    SESSION_KEY,
                    new CartSession()
                );
            }

            return (CartSession) session.getAttribute(SESSION_KEY);
        }
    }

    public Map<Long, Integer> getQuantities() {
        return quantities;
    }

    public Map<Long, OrderAccess> getOrders() {
        return orders;
    }

    public Attempt getPending() {
        return pending;
    }

    public void setPending(Attempt value) {
        pending = value;
    }

    public Long getLastOrderId() {
        return lastOrderId;
    }

    public void complete(
            SalesOrderResponse order,
            String token) {

        orders.put(
            order.id(),
            new OrderAccess(
                order.id(),
                order.orderNumber(),
                token
            )
        );

        lastOrderId = order.id();

        quantities.clear();

        pending = null;
    }

    public record OrderAccess(
            Long id,
            String orderNumber,
            String token) implements Serializable {

        public Long getId() {
            return id;
        }

        public String getOrderNumber() {
            return orderNumber;
        }
    }

    public record Attempt(
            String token,
            Map<String, Object> payload) implements Serializable {
    }

    public record OrderLink(
            Long id,
            String orderNumber) {
    }

    public List<OrderLink> orderLinks() {
        return orders.values()
            .stream()
            .map(order ->
                new OrderLink(
                    order.id(),
                    order.orderNumber()
                )
            )
            .toList();
    }
}