package com.agenticecommerce.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agenticecommerce.orders.domain.Order;
import com.agenticecommerce.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CreateOrderTest {

    private static final UUID ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");
    private static final Currency USD = Currency.getInstance("USD");
    private final RecordingRepository repository = new RecordingRepository();

    @Test
    void createsValidOrderUsingInjectedIdentityTimeAndCurrencyAndSavesExactlyOnce() {
        AtomicInteger idCalls = new AtomicInteger();
        CreateOrder useCase = new CreateOrder(repository, USD, Clock.fixed(NOW, ZoneOffset.UTC), () -> {
            idCalls.incrementAndGet();
            return ID;
        });
        Order order = useCase.execute(new CreateOrderCommand("customer-123", List.of(
                line("first", 2, "12.50"), line("second", 1, "0.00"))));

        assertThat(order.id()).isEqualTo(ID);
        assertThat(order.createdAt()).isEqualTo(NOW);
        assertThat(order.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.currency()).isEqualTo(USD);
        assertThat(order.lines()).extracting(item -> item.sku()).containsExactly("first", "second");
        assertThat(order.lines().get(0).lineTotal().amount()).isEqualTo(new BigDecimal("25.00"));
        assertThat(order.lines().get(1).lineTotal().amount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(order.total().amount()).isEqualTo(new BigDecimal("25.00"));
        assertThat(repository.saved).isSameAs(order);
        assertThat(repository.saveCalls).isEqualTo(1);
        assertThat(idCalls).hasValue(1);
    }

    @Test
    void truncatesCreationTimeToPostgresMicrosecondPrecision() {
        Instant clockTime = Instant.parse("2026-12-14T12:00:00.450532697Z");
        CreateOrder useCase = new CreateOrder(repository, USD, Clock.fixed(clockTime, ZoneOffset.UTC), () -> ID);

        Order order = useCase.execute(new CreateOrderCommand("customer", List.of(line("sku", 1, "1.00"))));

        assertThat(order.createdAt()).isEqualTo(Instant.parse("2026-12-14T12:00:00.450532Z"));
        assertThat(repository.saved.createdAt()).isEqualTo(order.createdAt());
    }

    @Test
    void invalidCommandsNeverCallSave() {
        CreateOrder useCase = useCase();
        List<CreateOrderCommand> invalid = new ArrayList<>();
        invalid.add(null);
        invalid.add(new CreateOrderCommand(null, List.of(line("s", 1, "1.00"))));
        invalid.add(new CreateOrderCommand(" ", List.of(line("s", 1, "1.00"))));
        invalid.add(new CreateOrderCommand("c".repeat(101), List.of(line("s", 1, "1.00"))));
        invalid.add(new CreateOrderCommand("c", null));
        invalid.add(new CreateOrderCommand("c", List.of()));
        invalid.add(new CreateOrderCommand("c", java.util.Collections.nCopies(101, line("s", 1, "0.00"))));
        invalid.add(new CreateOrderCommand("c", java.util.Arrays.asList((CreateOrderLineCommand) null)));
        invalid.add(new CreateOrderCommand("c", List.of(line("s", 0, "1.00"))));
        invalid.add(new CreateOrderCommand("c", List.of(line("s", 10_001, "1.00"))));
        invalid.add(new CreateOrderCommand("c", List.of(new CreateOrderLineCommand("s", 1, null))));
        invalid.add(new CreateOrderCommand("c", List.of(line("s", 1, "1.001"))));
        invalid.add(new CreateOrderCommand("c", List.of(line("s", 1, "-1.00"))));
        invalid.add(new CreateOrderCommand("c", List.of(line("s", 2, "9999999999999999.99"))));
        invalid.add(new CreateOrderCommand("c", List.of(
                line("first", 1, "9999999999999999.99"), line("second", 1, "0.01"))));
        for (CreateOrderCommand command : invalid) {
            assertThatThrownBy(() -> useCase.execute(command)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(repository.saveCalls).isZero();
    }

    @Test
    void nullBlankAndOverlengthSkusAreRejectedWithoutSaving() {
        CreateOrder useCase = useCase();
        for (String sku : new String[]{null, "  ", "s".repeat(65)}) {
            CreateOrderCommand command = new CreateOrderCommand("c", List.of(line(sku, 1, "1.00")));
            assertThatThrownBy(() -> useCase.execute(command)).isInstanceOf(IllegalArgumentException.class);
            assertThat(repository.saveCalls).isZero();
        }
    }

    @Test
    void threeDigitCurrencyLineMultiplicationAcceptsNumericMaximum() {
        CreateOrder useCase = new CreateOrder(repository, Currency.getInstance("BHD"),
                Clock.fixed(NOW, ZoneOffset.UTC), () -> ID);

        Order order = useCase.execute(new CreateOrderCommand("c", List.of(
                line("s", 3, "3333333333333333.333"))));

        assertThat(order.lines().get(0).lineTotal().amount())
                .isEqualTo(new BigDecimal("9999999999999999.999"));
        assertThat(order.total().amount()).isEqualTo(new BigDecimal("9999999999999999.999"));
        assertThat(repository.saveCalls).isEqualTo(1);
    }

    @Test
    void threeDigitCurrencyLineMultiplicationRejectsOneThousandthAboveMaximumWithoutSaving() {
        CreateOrder useCase = new CreateOrder(repository, Currency.getInstance("BHD"),
                Clock.fixed(NOW, ZoneOffset.UTC), () -> ID);

        assertThatThrownBy(() -> useCase.execute(new CreateOrderCommand("c", List.of(
                line("s", 2, "5000000000000000.000")))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(repository.saveCalls).isZero();
    }

    @Test
    void rejectsUnsupportedConfiguredCurrency() {
        assertThatThrownBy(() -> new CreateOrder(repository, Currency.getInstance("XXX"),
                Clock.fixed(NOW, ZoneOffset.UTC), () -> ID)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void propagatesRepositoryFailureWithoutRetrying() {
        repository.failure = new IllegalStateException("storage unavailable");

        assertThatThrownBy(() -> useCase().execute(new CreateOrderCommand("c", List.of(line("s", 1, "1.00")))))
                .isSameAs(repository.failure);
        assertThat(repository.saveCalls).isEqualTo(1);
    }

    @Test
    void doesNotClassifyRepositoryArgumentFailureAsInvalidOrder() {
        repository.failure = new IllegalArgumentException("internal storage failure");

        assertThatThrownBy(() -> useCase().execute(new CreateOrderCommand("c", List.of(line("s", 1, "1.00")))))
                .isSameAs(repository.failure);
        assertThat(repository.saveCalls).isEqualTo(1);
    }

    private CreateOrder useCase() {
        return new CreateOrder(repository, USD, Clock.fixed(NOW, ZoneOffset.UTC), () -> ID);
    }

    private static CreateOrderLineCommand line(String sku, int quantity, String price) {
        return new CreateOrderLineCommand(sku, quantity, new BigDecimal(price));
    }

    private static final class RecordingRepository implements OrderRepository {
        private Order saved;
        private int saveCalls;
        private RuntimeException failure;

        @Override
        public void save(Order order) {
            saveCalls++;
            if (failure != null) {
                throw failure;
            }
            saved = order;
        }

        @Override
        public Optional<Order> findById(UUID id) {
            throw new AssertionError("CreateOrder must not read from repository");
        }
    }
}
