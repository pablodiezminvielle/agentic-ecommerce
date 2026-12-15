package com.agenticecommerce.orders.adapters.in.rest;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

record CreateOrderLineRequest(
        @NotBlank @Size(max = 64) String sku,
        @NotNull @Min(1) @Max(10_000) Integer quantity,
        @NotNull @DecimalMin("0") BigDecimal unitPrice) {
}
