package com.agenticecommerce.orders.adapters.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false, length = 100)
    private String customerId;

    @Column(nullable = false, length = 20)
    private String status;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal total;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected OrderEntity() {
    }

    OrderEntity(UUID id, String customerId, String status, String currency, BigDecimal total, Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.status = status;
        this.currency = currency;
        this.total = total;
        this.createdAt = createdAt;
    }

    UUID id() { return id; }
    String customerId() { return customerId; }
    String status() { return status; }
    String currency() { return currency; }
    BigDecimal total() { return total; }
    Instant createdAt() { return createdAt; }
}
