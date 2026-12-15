package com.agenticecommerce.orders.application;

import com.agenticecommerce.orders.domain.Order;
import java.util.Optional;
import java.util.UUID;

public final class GetOrder {

    private final OrderRepository repository;

    public GetOrder(OrderRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("Repository is required");
        }
        this.repository = repository;
    }

    public Optional<Order> execute(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Order ID is required");
        }
        return repository.findById(id);
    }
}
