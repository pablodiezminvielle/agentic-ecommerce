package com.agenticecommerce.orders.adapters.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_lines")
@IdClass(OrderLineId.class)
class OrderLineEntity {

    @Id
    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Id
    @Column(name = "line_number", nullable = false)
    private Integer lineNumber;

    @Column(nullable = false, length = 64)
    private String sku;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 3)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 19, scale = 3)
    private BigDecimal lineTotal;

    protected OrderLineEntity() {
    }

    OrderLineEntity(UUID orderId, int lineNumber, String sku, int quantity,
                    BigDecimal unitPrice, BigDecimal lineTotal) {
        this.orderId = orderId;
        this.lineNumber = lineNumber;
        this.sku = sku;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
    }

    String sku() { return sku; }
    int quantity() { return quantity; }
    BigDecimal unitPrice() { return unitPrice; }
    BigDecimal lineTotal() { return lineTotal; }
}
