package com.agenticecommerce.orders.application;

public final class InvalidOrderException extends IllegalArgumentException {

    InvalidOrderException(String message, Throwable cause) {
        super(message, cause);
    }
}
