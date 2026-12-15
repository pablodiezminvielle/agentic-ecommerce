package com.agenticecommerce.orders.adapters.in.rest;

import com.agenticecommerce.orders.application.CreateOrder;
import com.agenticecommerce.orders.application.CreateOrderCommand;
import com.agenticecommerce.orders.application.CreateOrderLineCommand;
import com.agenticecommerce.orders.application.GetOrder;
import com.agenticecommerce.orders.domain.Order;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
class OrderController {

    private final CreateOrder createOrder;
    private final GetOrder getOrder;

    OrderController(CreateOrder createOrder, GetOrder getOrder) {
        this.createOrder = createOrder;
        this.getOrder = getOrder;
    }

    @PostMapping
    ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request) {
        Order order = createOrder.execute(new CreateOrderCommand(request.customerId(), request.lines().stream()
                .map(line -> new CreateOrderLineCommand(line.sku(), line.quantity(), line.unitPrice())).toList()));
        return ResponseEntity.created(URI.create("/api/v1/orders/" + order.id())).body(OrderResponse.from(order));
    }

    @GetMapping("/{id}")
    OrderResponse get(@PathVariable UUID id) {
        return getOrder.execute(id).map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }
}
