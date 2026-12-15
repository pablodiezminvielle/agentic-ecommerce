package com.agenticecommerce.orders.domain;

public final class OrderLine {

    private final String sku;
    private final int quantity;
    private final Money unitPrice;
    private final Money lineTotal;

    private OrderLine(String sku, int quantity, Money unitPrice, Money lineTotal) {
        this.sku = sku;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
    }

    public static OrderLine create(String sku, int quantity, Money unitPrice) {
        if (sku == null || sku.isBlank() || sku.length() > 64) {
            throw new IllegalArgumentException("SKU must be nonblank and at most 64 characters");
        }
        if (quantity < 1 || quantity > 10_000) {
            throw new IllegalArgumentException("Quantity must be between 1 and 10000");
        }
        if (unitPrice == null) {
            throw new IllegalArgumentException("Unit price is required");
        }
        return new OrderLine(sku, quantity, unitPrice, unitPrice.multiply(quantity));
    }

    public static OrderLine reconstruct(String sku, int quantity, Money unitPrice, Money storedLineTotal) {
        OrderLine line = create(sku, quantity, unitPrice);
        if (storedLineTotal == null || !line.lineTotal.equals(storedLineTotal)) {
            throw new IllegalArgumentException("Stored line total does not match calculated total");
        }
        return line;
    }

    public String sku() {
        return sku;
    }

    public int quantity() {
        return quantity;
    }

    public Money unitPrice() {
        return unitPrice;
    }

    public Money lineTotal() {
        return lineTotal;
    }
}
