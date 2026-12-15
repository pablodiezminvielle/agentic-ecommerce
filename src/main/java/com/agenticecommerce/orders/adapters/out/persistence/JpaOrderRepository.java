package com.agenticecommerce.orders.adapters.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaOrderRepository extends JpaRepository<OrderEntity, UUID> {
}
