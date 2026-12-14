package com.agenticecommerce.orders.adapters.out.persistence;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

class OrderLineId implements Serializable {

    private UUID orderId;
    private Integer lineNumber;

    public OrderLineId() {
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof OrderLineId that)) {
            return false;
        }
        return Objects.equals(orderId, that.orderId) && Objects.equals(lineNumber, that.lineNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, lineNumber);
    }
}
