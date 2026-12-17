package com.agenticecommerce.orders.application;

import com.agenticecommerce.orders.domain.Money;
import com.agenticecommerce.orders.domain.Order;
import com.agenticecommerce.orders.domain.OrderLine;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public final class CreateOrder {

    private final OrderRepository repository;
    private final Currency currency;
    private final Clock clock;
    private final Supplier<UUID> uuidSupplier;

    public CreateOrder(OrderRepository repository, Currency currency, Clock clock, Supplier<UUID> uuidSupplier) {
        if (repository == null || clock == null || uuidSupplier == null) {
            throw new IllegalArgumentException("Repository, clock, and UUID supplier are required");
        }
        Money.minorDigits(currency);
        this.repository = repository;
        this.currency = currency;
        this.clock = clock;
        this.uuidSupplier = uuidSupplier;
    }

    public Order execute(CreateOrderCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Create order command is required");
        }
        if (command.lines() == null) {
            throw new IllegalArgumentException("Order lines are required");
        }
        if (command.lines().isEmpty() || command.lines().size() > 100) {
            throw new IllegalArgumentException("Order must have 1 to 100 lines");
        }
        UUID id = uuidSupplier.get();
        Instant createdAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Order order;
        try {
            List<OrderLine> lines = new ArrayList<>(command.lines().size());
            for (CreateOrderLineCommand line : command.lines()) {
                if (line == null) {
                    throw new IllegalArgumentException("Order line command is required");
                }
                lines.add(OrderLine.create(line.sku(), line.quantity(), Money.of(line.unitPrice(), currency)));
            }
            order = Order.create(id, command.customerId(), createdAt, currency, lines);
        } catch (IllegalArgumentException exception) {
            throw new InvalidOrderException(exception.getMessage(), exception);
        }
        repository.save(order);
        return order;
    }
}
