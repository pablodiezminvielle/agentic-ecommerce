package com.agenticecommerce.orders.adapters.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaOrderLineRepository extends JpaRepository<OrderLineEntity, OrderLineId> {

    List<OrderLineEntity> findByOrderIdOrderByLineNumberAsc(UUID orderId);
}
