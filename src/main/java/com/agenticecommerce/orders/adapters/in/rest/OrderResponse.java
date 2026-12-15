package com.agenticecommerce.orders.adapters.in.rest;

import com.agenticecommerce.orders.domain.Order;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record OrderResponse(UUID id, String customerId, String status, String currency, Instant createdAt,
                     List<OrderLineResponse> lines, BigDecimal total) {

    static OrderResponse from(Order order) {
        return new OrderResponse(order.id(), order.customerId(), order.status().name(),
                order.currency().getCurrencyCode(), order.createdAt(),
                order.lines().stream().map(line -> new OrderLineResponse(line.sku(), line.quantity(),
                        line.unitPrice().amount(), line.lineTotal().amount())).toList(), order.total().amount());
    }

    record OrderLineResponse(String sku, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
    }
}
