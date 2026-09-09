package com.fashion.commerce.shared.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.*;

class MoneyTest {

    private static final Currency INR = Currency.getInstance("INR");

    @Test
    void scales_to_currency_fraction_digits() {
        assertThat(Money.of("1799.005", "INR").amount()).isEqualByComparingTo("1799.01");
    }

    @Test
    void adds_and_subtracts() {
        assertThat(Money.of("1800.00", "INR").plus(Money.of("200.50", "INR")).amount())
            .isEqualByComparingTo("2000.50");
        assertThat(Money.of("1800.00", "INR").minus(Money.of("300.00", "INR")).amount())
            .isEqualByComparingTo("1500.00");
    }

    @Test
    void rejects_mixed_currency() {
        assertThatThrownBy(() -> Money.of("10", "INR").plus(Money.of("10", "USD")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Currency mismatch");
    }

    /** Guards the scenario suite's "a promotion can never drive the total negative". */
    @Test
    void floors_at_zero() {
        Money over = Money.of("1200.00", "INR").minus(Money.of("5000.00", "INR"));
        assertThat(over.isNegative()).isTrue();
        assertThat(over.atLeastZero().amount()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void multiplies_by_quantity() {
        assertThat(Money.of("900.00", "INR").multiply(3).amount()).isEqualByComparingTo("2700.00");
    }

    @Test
    void zero_has_currency() {
        assertThat(Money.zero(INR).currency()).isEqualTo(INR);
    }
}
