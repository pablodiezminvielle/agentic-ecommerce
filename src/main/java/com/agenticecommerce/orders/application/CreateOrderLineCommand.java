package com.agenticecommerce.orders.application;

import java.math.BigDecimal;

public record CreateOrderLineCommand(String sku, int quantity, BigDecimal unitPrice) {
}
