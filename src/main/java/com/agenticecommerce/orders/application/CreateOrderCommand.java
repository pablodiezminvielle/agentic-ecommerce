package com.agenticecommerce.orders.application;

import java.util.List;

public record CreateOrderCommand(String customerId, List<CreateOrderLineCommand> lines) {
}
