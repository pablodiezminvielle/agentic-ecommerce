package com.agenticecommerce.orders.adapters.out.persistence;

import com.agenticecommerce.orders.application.OrderRepository;
import com.agenticecommerce.orders.domain.Money;
import com.agenticecommerce.orders.domain.Order;
import com.agenticecommerce.orders.domain.OrderLine;
import com.agenticecommerce.orders.domain.OrderStatus;
import jakarta.persistence.EntityManager;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class OrderPersistenceAdapter implements OrderRepository {

    private final JpaOrderRepository orders;
    private final JpaOrderLineRepository lines;
    private final EntityManager entityManager;

    OrderPersistenceAdapter(JpaOrderRepository orders, JpaOrderLineRepository lines, EntityManager entityManager) {
        this.orders = orders;
        this.lines = lines;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void save(Order order) {
        entityManager.persist(new OrderEntity(order.id(), order.customerId(), order.status().name(),
                order.currency().getCurrencyCode(), order.total().amount(), order.createdAt()));
        for (int index = 0; index < order.lines().size(); index++) {
            OrderLine line = order.lines().get(index);
            entityManager.persist(new OrderLineEntity(order.id(), index + 1, line.sku(), line.quantity(),
                    line.unitPrice().amount(), line.lineTotal().amount()));
        }
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(UUID id) {
        return orders.findById(id).map(entity -> {
            Currency currency = Currency.getInstance(entity.currency());
            List<OrderLine> restoredLines = lines.findByOrderIdOrderByLineNumberAsc(id).stream()
                    .map(line -> OrderLine.reconstruct(line.sku(), line.quantity(),
                            Money.of(line.unitPrice(), currency), Money.of(line.lineTotal(), currency)))
                    .toList();
            return Order.reconstruct(entity.id(), entity.customerId(), OrderStatus.valueOf(entity.status()),
                    entity.createdAt(), currency, restoredLines, Money.of(entity.total(), currency));
        });
    }
}
