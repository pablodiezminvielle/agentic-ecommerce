package com.agenticecommerce.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final UUID ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    private static final Instant CREATED_AT = Instant.parse("2026-12-14T12:00:00Z");
    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency JPY = Currency.getInstance("JPY");

    @Test
    void calculatesLineAndOrderTotalsAndAllowsZeroPrices() {
        Order order = order("customer-123", List.of(
                line("first", 2, "12.50"), line("second", 1, "0.00")));

        assertThat(order.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.lines()).extracting(OrderLine::sku).containsExactly("first", "second");
        assertThat(order.lines().get(0).lineTotal().amount()).isEqualTo(new BigDecimal("25.00"));
        assertThat(order.lines().get(1).lineTotal().amount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(order.total().amount()).isEqualTo(new BigDecimal("25.00"));
        assertThat(order.customerId()).isEqualTo("customer-123");
    }

    @Test
    void allZeroPricedLinesProduceZeroLineTotalsAndZeroOrderTotal() {
        Order order = order("customer-123", List.of(
                line("first", 2, "0.00"), line("second", 10_000, "0.00")));

        assertThat(order.lines()).extracting(item -> item.lineTotal().amount())
                .containsExactly(new BigDecimal("0.00"), new BigDecimal("0.00"));
        assertThat(order.total().amount()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void preservesOpaqueIdsAndSkusWithoutTrimming() {
        Order order = order(" customer ", List.of(line(" sku ", 1, "1.00"), line(" sku ", 1, "1.00")));

        assertThat(order.customerId()).isEqualTo(" customer ");
        assertThat(order.lines()).extracting(OrderLine::sku).containsExactly(" sku ", " sku ");
    }

    @Test
    void enforcesCustomerAndSkuLengthBoundaries() {
        assertThat(order("c".repeat(100), List.of(line("s".repeat(64), 1, "1.00"))).lines())
                .hasSize(1);
        assertThatThrownBy(() -> order("c".repeat(101), List.of(line("s", 1, "1.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line("s".repeat(65), 1, "1.00"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order(null, List.of(line("s", 1, "1.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order("  ", List.of(line("s", 1, "1.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(null, 1, "1.00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line("  ", 1, "1.00")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enforcesQuantityAndLineCountBoundaries() {
        assertThat(line("s", 1, "1.00").quantity()).isEqualTo(1);
        assertThat(line("s", 10_000, "0.00").quantity()).isEqualTo(10_000);
        assertThatThrownBy(() -> line("s", 0, "1.00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line("s", 10_001, "1.00")).isInstanceOf(IllegalArgumentException.class);
        assertThat(order("c", List.of(line("s", 1, "0.00"))).lines()).hasSize(1);
        List<OrderLine> hundred = new ArrayList<>();
        for (int index = 0; index < 100; index++) {
            hundred.add(line("s", 1, "0.00"));
        }
        assertThat(order("c", hundred).lines()).hasSize(100);
        assertThatThrownBy(() -> order("c", List.of())).isInstanceOf(IllegalArgumentException.class);
        hundred.add(line("s", 1, "0.00"));
        assertThatThrownBy(() -> order("c", hundred)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullAndMixedCurrencyComponents() {
        assertThatThrownBy(() -> Order.create(null, "c", CREATED_AT, USD, List.of(line("s", 1, "1.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.create(ID, "c", null, USD, List.of(line("s", 1, "1.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.create(ID, "c", CREATED_AT, null, List.of(line("s", 1, "1.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.create(ID, "c", CREATED_AT, USD, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.create(ID, "c", CREATED_AT, USD, Arrays.asList((OrderLine) null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OrderLine.create("s", 1, null))
                .isInstanceOf(IllegalArgumentException.class);
        OrderLine yenLine = OrderLine.create("s", 1, Money.of(BigDecimal.ONE, JPY));
        assertThatThrownBy(() -> order("c", List.of(yenLine))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void creationAndReconstructionDefensivelyCopyLinesAndExposeImmutableLists() {
        List<OrderLine> creationInput = new ArrayList<>(List.of(line("first", 1, "1.00")));
        Order created = order("c", creationInput);
        creationInput.set(0, line("replacement", 1, "2.00"));
        creationInput.add(line("extra", 1, "1.00"));
        assertThat(created.lines()).extracting(OrderLine::sku).containsExactly("first");
        assertThatThrownBy(() -> created.lines().add(line("extra", 1, "1.00")))
                .isInstanceOf(UnsupportedOperationException.class);

        List<OrderLine> storedLines = new ArrayList<>(List.of(line("stored", 1, "1.00")));
        Order reconstructed = Order.reconstruct(ID, "c", OrderStatus.CREATED, CREATED_AT, USD,
                storedLines, Money.of(new BigDecimal("1.000"), USD));
        storedLines.clear();
        assertThat(reconstructed.lines()).extracting(OrderLine::sku).containsExactly("stored");
        assertThatThrownBy(() -> reconstructed.lines().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void reconstructsHistoricalValuesAndValidatesPersistedTotals() {
        OrderLine second = OrderLine.reconstruct("second", 1,
                Money.of(new BigDecimal("0.000"), USD), Money.of(new BigDecimal("0.000"), USD));
        OrderLine first = OrderLine.reconstruct("first", 2,
                Money.of(new BigDecimal("12.500"), USD), Money.of(new BigDecimal("25.000"), USD));
        Order restored = Order.reconstruct(ID, "c", OrderStatus.CREATED, CREATED_AT, USD,
                List.of(second, first), Money.of(new BigDecimal("25.000"), USD));

        assertThat(restored.id()).isEqualTo(ID);
        assertThat(restored.createdAt()).isEqualTo(CREATED_AT);
        assertThat(restored.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(restored.currency()).isEqualTo(USD);
        assertThat(restored.lines()).extracting(OrderLine::sku).containsExactly("second", "first");
        assertThat(restored.total().amount()).isEqualTo(new BigDecimal("25.00"));
        assertThatThrownBy(() -> OrderLine.reconstruct("s", 2, Money.of(new BigDecimal("1.00"), USD),
                Money.of(new BigDecimal("1.00"), USD))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.reconstruct(ID, "c", OrderStatus.CREATED, CREATED_AT, USD,
                List.of(first), Money.of(new BigDecimal("24.99"), USD)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.reconstruct(ID, "c", null, CREATED_AT, USD,
                List.of(first), Money.of(new BigDecimal("25.00"), USD)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsLineAndOrderTotalOverflow() {
        assertThatThrownBy(() -> line("s", 2, "9999999999999999.99"))
                .isInstanceOf(IllegalArgumentException.class);
        List<OrderLine> lines = List.of(line("first", 1, "9999999999999999.99"),
                line("second", 1, "0.01"));
        assertThatThrownBy(() -> order("c", lines)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Order order(String customerId, List<OrderLine> lines) {
        return Order.create(ID, customerId, CREATED_AT, USD, lines);
    }

    private static OrderLine line(String sku, int quantity, String price) {
        return OrderLine.create(sku, quantity, Money.of(new BigDecimal(price), USD));
    }
}
