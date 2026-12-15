package com.agenticecommerce.orders.adapters.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agenticecommerce.orders.application.CreateOrder;
import com.agenticecommerce.orders.application.CreateOrderCommand;
import com.agenticecommerce.orders.application.CreateOrderLineCommand;
import com.agenticecommerce.orders.application.GetOrder;
import com.agenticecommerce.orders.application.OrderRepository;
import com.agenticecommerce.orders.domain.Money;
import com.agenticecommerce.orders.domain.Order;
import com.agenticecommerce.orders.domain.OrderLine;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
class OrderPersistenceAdapterIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.12");

    @Autowired
    private OrderRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void savesAndLoadsCompleteAggregateInOriginalOrder() {
        Currency usd = Currency.getInstance("USD");
        UUID id = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-12-14T12:00:00Z");
        Order order = Order.create(id, " customer-123 ", createdAt, usd, List.of(
                OrderLine.create("second", 2, Money.of(new BigDecimal("12.50"), usd)),
                OrderLine.create("first", 1, Money.of(new BigDecimal("0.00"), usd))));

        repository.save(order);
        entityManager.clear();
        Order restored = repository.findById(id).orElseThrow();

        assertThat(restored.id()).isEqualTo(id);
        assertThat(restored.customerId()).isEqualTo(" customer-123 ");
        assertThat(restored.createdAt()).isEqualTo(createdAt);
        assertThat(restored.status()).isEqualTo(order.status());
        assertThat(restored.currency()).isEqualTo(usd);
        assertThat(restored.lines()).extracting(OrderLine::sku).containsExactly("second", "first");
        assertThat(restored.lines()).extracting(OrderLine::quantity).containsExactly(2, 1);
        assertThat(restored.lines()).extracting(line -> line.unitPrice().amount())
                .containsExactly(new BigDecimal("12.50"), new BigDecimal("0.00"));
        assertThat(restored.lines()).extracting(line -> line.lineTotal().amount())
                .containsExactly(new BigDecimal("25.00"), new BigDecimal("0.00"));
        assertThat(restored.total().amount()).isEqualByComparingTo("25.00");
        assertThat(jdbc.queryForList("select line_number from order_lines where order_id = ? order by line_number",
                Integer.class, id)).containsExactly(1, 2);
    }

    @Test
    void retainsHistoricalCurrencyAfterConfiguredCurrencyChanges() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-14T12:00:00Z"), ZoneOffset.UTC);
        Order dollarOrder = new CreateOrder(repository, Currency.getInstance("USD"), clock, UUID::randomUUID)
                .execute(new CreateOrderCommand("customer", List.of(
                        new CreateOrderLineCommand("dollar", 2, new BigDecimal("1.25")))));
        new CreateOrder(repository, Currency.getInstance("JPY"), clock, UUID::randomUUID)
                .execute(new CreateOrderCommand("customer", List.of(
                        new CreateOrderLineCommand("yen", 1, new BigDecimal("5")))));

        entityManager.clear();
        Order restored = new GetOrder(repository).execute(dollarOrder.id()).orElseThrow();

        assertThat(restored.currency()).isEqualTo(Currency.getInstance("USD"));
        assertThat(restored.lines().getFirst().unitPrice().currency()).isEqualTo(Currency.getInstance("USD"));
        assertThat(restored.total().amount()).isEqualByComparingTo("2.50");
    }

    @Test
    void rollsBackParentWhenChildViolatesDatabaseConstraint() {
        UUID id = UUID.randomUUID();
        Currency usd = Currency.getInstance("USD");
        Order order = Order.create(id, "customer", Instant.now(), usd,
                List.of(OrderLine.create("valid", 1, Money.of(BigDecimal.ONE, usd)),
                        OrderLine.create("FAIL-DB", 1, Money.of(BigDecimal.ONE, usd))));
        jdbc.execute("alter table order_lines add constraint test_reject_sku check (sku <> 'FAIL-DB')");
        try {
            assertThatThrownBy(() -> repository.save(order)).isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("alter table order_lines drop constraint test_reject_sku");
        }

        entityManager.clear();
        assertThat(repository.findById(id)).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from orders where id = ?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from order_lines where order_id = ?", Integer.class, id))
                .isZero();
    }

    @Test
    void rejectsDuplicateOrderIdWithoutChangingStoredAggregate() {
        UUID id = UUID.randomUUID();
        Currency usd = Currency.getInstance("USD");
        Instant createdAt = Instant.parse("2026-12-14T12:00:00Z");
        Order original = Order.create(id, "original-customer", createdAt, usd, List.of(
                OrderLine.create("first", 2, Money.of(new BigDecimal("3.25"), usd)),
                OrderLine.create("second", 1, Money.of(new BigDecimal("1.00"), usd))));
        repository.save(original);
        entityManager.clear();

        Order duplicate = Order.create(id, "replacement-customer", createdAt.plusSeconds(60), usd,
                List.of(OrderLine.create("replacement", 1, Money.of(new BigDecimal("9.00"), usd))));
        assertThatThrownBy(() -> repository.save(duplicate)).isInstanceOf(RuntimeException.class);

        entityManager.clear();
        Order restored = repository.findById(id).orElseThrow();
        assertThat(restored.customerId()).isEqualTo(original.customerId());
        assertThat(restored.createdAt()).isEqualTo(original.createdAt());
        assertThat(restored.total()).isEqualTo(original.total());
        assertThat(restored.lines()).extracting(OrderLine::sku).containsExactly("first", "second");
        assertThat(restored.lines()).extracting(line -> line.lineTotal().amount())
                .containsExactly(new BigDecimal("6.50"), new BigDecimal("1.00"));
        assertThat(jdbc.queryForObject("select count(*) from order_lines where order_id = ?", Integer.class, id))
                .isEqualTo(2);
    }

    @Test
    void enforcesMigratedDatabaseConstraints() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertOrder(UUID.randomUUID(), "CANCELLED", BigDecimal.ZERO))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> insertOrder(UUID.randomUUID(), "CREATED", new BigDecimal("-0.01")))
                .isInstanceOf(RuntimeException.class);
        insertOrder(id, "CREATED", BigDecimal.ZERO);

        assertThatThrownBy(() -> insertLine(id, 0, 1, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> insertLine(id, 1, 0, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> insertLine(id, 1, 1, new BigDecimal("-0.01"), BigDecimal.ONE))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> insertLine(id, 1, 1, BigDecimal.ONE, new BigDecimal("-0.01")))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> insertLine(UUID.randomUUID(), 1, 1, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(RuntimeException.class);

        insertLine(id, 1, 1, BigDecimal.ONE, BigDecimal.ONE);
        assertThatThrownBy(() -> insertLine(id, 1, 1, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("select count(*) from order_lines where order_id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    private void insertOrder(UUID id, String status, BigDecimal total) {
        jdbc.update("insert into orders (id, customer_id, status, currency, total, created_at) "
                + "values (?, ?, ?, ?, ?, ?)", id, "customer", status, "USD", total,
                java.sql.Timestamp.from(Instant.now()));
    }

    private void insertLine(UUID orderId, int lineNumber, int quantity, BigDecimal unitPrice,
                            BigDecimal lineTotal) {
        jdbc.update("insert into order_lines (order_id, line_number, sku, quantity, unit_price, line_total) "
                + "values (?, ?, ?, ?, ?, ?)", orderId, lineNumber, "sku", quantity, unitPrice, lineTotal);
    }
}
