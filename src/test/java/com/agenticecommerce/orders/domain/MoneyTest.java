package com.agenticecommerce.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency JPY = Currency.getInstance("JPY");
    private static final Currency BHD = Currency.getInstance("BHD");

    @Test
    void acceptsSupportedCurrencyScalesAndTrailingZeroesWithoutRounding() {
        assertThat(Money.of(new BigDecimal("12.000"), JPY).amount()).isEqualTo(new BigDecimal("12"));
        assertThat(Money.of(new BigDecimal("1.2300"), USD).amount()).isEqualTo(new BigDecimal("1.23"));
        assertThat(Money.of(new BigDecimal("1.2340"), BHD).amount()).isEqualTo(new BigDecimal("1.234"));
    }

    @Test
    void rejectsNonzeroDigitsBeyondCurrencyPrecision() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("1.01"), JPY)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.of(new BigDecimal("1.231"), USD)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.of(new BigDecimal("1.2341"), BHD)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void equivalentAcceptedScalesHaveEqualMoneyValuesAndHashCodes() {
        Money first = Money.of(new BigDecimal("1.2"), USD);
        Money second = Money.of(new BigDecimal("1.200"), USD);

        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
        assertThat(first).isNotEqualTo(Money.of(new BigDecimal("1.21"), USD));
        assertThat(first).isNotEqualTo(Money.of(new BigDecimal("1.2"), BHD));
    }

    @Test
    void rejectsNullUnsupportedNegativeAndOutOfRangeAmounts() {
        assertThatThrownBy(() -> Money.of(null, USD)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.of(BigDecimal.ONE, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.of(BigDecimal.ONE, Currency.getInstance("XXX")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.of(new BigDecimal("-0.01"), USD))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Money.of(new BigDecimal("0.00"), USD).amount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(Money.of(new BigDecimal("9999999999999999.999"), BHD).amount())
                .isEqualTo(new BigDecimal("9999999999999999.999"));
        assertThatThrownBy(() -> Money.of(new BigDecimal("10000000000000000.000"), BHD))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.of(new BigDecimal("1E+1000000"), USD))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void additionAndMultiplicationAreExactAndRangeChecked() {
        Money price = Money.of(new BigDecimal("1.25"), USD);
        assertThat(price.multiply(2).amount()).isEqualTo(new BigDecimal("2.50"));
        assertThat(price.add(Money.of(new BigDecimal("0.75"), USD)).amount())
                .isEqualTo(new BigDecimal("2.00"));
        assertThatThrownBy(() -> price.add(Money.of(BigDecimal.ONE, JPY)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> price.add(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> price.multiply(-1)).isInstanceOf(IllegalArgumentException.class);
        Money maximumUsd = Money.of(new BigDecimal("9999999999999999.99"), USD);
        assertThatThrownBy(() -> maximumUsd.add(Money.of(new BigDecimal("0.01"), USD)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> maximumUsd.multiply(2)).isInstanceOf(IllegalArgumentException.class);
    }
}
