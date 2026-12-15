package com.agenticecommerce.orders.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

public final class Order {

    private final UUID id;
    private final String customerId;
    private final OrderStatus status;
    private final Instant createdAt;
    private final Currency currency;
    private final List<OrderLine> lines;
    private final Money total;

    private Order(UUID id, String customerId, OrderStatus status, Instant createdAt,
                  Currency currency, List<OrderLine> lines) {
        if (id == null) {
            throw new IllegalArgumentException("Order ID is required");
        }
        if (customerId == null || customerId.isBlank() || customerId.length() > 100) {
            throw new IllegalArgumentException("Customer ID must be nonblank and at most 100 characters");
        }
        if (status != OrderStatus.CREATED) {
            throw new IllegalArgumentException("Order status must be CREATED");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Creation timestamp is required");
        }
        if (lines == null || lines.isEmpty() || lines.size() > 100) {
            throw new IllegalArgumentException("Order must have 1 to 100 lines");
        }
        List<OrderLine> copiedLines;
        try {
            copiedLines = List.copyOf(lines);
        } catch (NullPointerException exception) {
            throw new IllegalArgumentException("Order line is required", exception);
        }
        Money sum = Money.zero(currency);
        for (OrderLine line : copiedLines) {
            if (line == null) {
                throw new IllegalArgumentException("Order line is required");
            }
            if (!currency.equals(line.unitPrice().currency())) {
                throw new IllegalArgumentException("Line currency must match order currency");
            }
            sum = sum.add(line.lineTotal());
        }
        this.id = id;
        this.customerId = customerId;
        this.status = status;
        this.createdAt = createdAt;
        this.currency = currency;
        this.lines = copiedLines;
        this.total = sum;
    }

    public static Order create(UUID id, String customerId, Instant createdAt,
                               Currency currency, List<OrderLine> lines) {
        return new Order(id, customerId, OrderStatus.CREATED, createdAt, currency, lines);
    }

    public static Order reconstruct(UUID id, String customerId, OrderStatus status, Instant createdAt,
                                    Currency currency, List<OrderLine> lines, Money storedTotal) {
        Order order = new Order(id, customerId, status, createdAt, currency, lines);
        if (storedTotal == null || !order.total.equals(storedTotal)) {
            throw new IllegalArgumentException("Stored order total does not match calculated total");
        }
        return order;
    }

    public UUID id() {
        return id;
    }

    public String customerId() {
        return customerId;
    }

    public OrderStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Currency currency() {
        return currency;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Money total() {
        return total;
    }
}
