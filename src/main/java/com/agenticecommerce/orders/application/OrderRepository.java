package com.agenticecommerce.orders.application;

import com.agenticecommerce.orders.domain.Order;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    // The implementation must persist the complete aggregate atomically.
    void save(Order order);

    // Return the complete aggregate with lines in their original order.
    Optional<Order> findById(UUID id);
}
