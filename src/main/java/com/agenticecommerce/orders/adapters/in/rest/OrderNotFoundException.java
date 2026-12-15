package com.agenticecommerce.orders.adapters.in.rest;

import java.util.UUID;

final class OrderNotFoundException extends RuntimeException {

    OrderNotFoundException(UUID id) {
        super("Order " + id + " was not found");
    }
}
