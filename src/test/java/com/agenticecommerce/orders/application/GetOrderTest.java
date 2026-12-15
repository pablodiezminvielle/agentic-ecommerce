package com.agenticecommerce.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agenticecommerce.orders.domain.Money;
import com.agenticecommerce.orders.domain.Order;
import com.agenticecommerce.orders.domain.OrderLine;
import com.agenticecommerce.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GetOrderTest {

    private static final UUID ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    private static final Instant CREATED_AT = Instant.parse("2026-12-14T12:00:00Z");
    private final ReadingRepository repository = new ReadingRepository();
    private final GetOrder useCase = new GetOrder(repository);

    @Test
    void returnsCompleteHistoricalAggregateWithStoredCurrencyAndLineOrder() {
        Currency jpy = Currency.getInstance("JPY");
        repository.order = Order.reconstruct(ID, "customer-123", OrderStatus.CREATED, CREATED_AT, jpy,
                List.of(OrderLine.reconstruct("first", 2, Money.of(new BigDecimal("10.000"), jpy),
                                Money.of(new BigDecimal("20.000"), jpy)),
                        OrderLine.reconstruct("second", 1, Money.of(BigDecimal.ZERO, jpy),
                                Money.of(BigDecimal.ZERO, jpy))), Money.of(new BigDecimal("20.000"), jpy));

        Optional<Order> result = useCase.execute(ID);

        assertThat(result).containsSame(repository.order);
        assertThat(result.orElseThrow().currency()).isEqualTo(jpy);
        assertThat(result.orElseThrow().lines()).extracting(OrderLine::sku).containsExactly("first", "second");
        assertThat(result.orElseThrow().total().amount()).isEqualTo(new BigDecimal("20"));
        assertThat(repository.requestedId).isEqualTo(ID);
    }

    @Test
    void validMissingIdReturnsEmpty() {
        assertThat(useCase.execute(ID)).isEmpty();
        assertThat(repository.findCalls).isEqualTo(1);
    }

    @Test
    void nullIdThrowsBeforeRepositoryCall() {
        assertThatThrownBy(() -> useCase.execute(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(repository.findCalls).isZero();
    }

    @Test
    void propagatesRepositoryFailure() {
        repository.failure = new IllegalStateException("storage unavailable");
        assertThatThrownBy(() -> useCase.execute(ID)).isSameAs(repository.failure);
        assertThat(repository.findCalls).isEqualTo(1);
    }

    private static final class ReadingRepository implements OrderRepository {
        private Order order;
        private UUID requestedId;
        private int findCalls;
        private RuntimeException failure;

        @Override
        public void save(Order order) {
            throw new AssertionError("GetOrder must not save to repository");
        }

        @Override
        public Optional<Order> findById(UUID id) {
            findCalls++;
            requestedId = id;
            if (failure != null) {
                throw failure;
            }
            return Optional.ofNullable(order);
        }
    }
}
