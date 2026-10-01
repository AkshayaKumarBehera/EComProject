package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.PriceRoundingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Commercial endings land on the nearer .99, not the one above.
 *
 * <p>The earlier rule took the smallest ending at or above the computed amount,
 * so 100.00 became 100.99. That protects margin and destroys the reason the
 * strategy exists: 100.99 does not read as cheaper than 100. Ending prices in
 * .99 is a psychological device, and rounding away from the round number
 * inverts it.
 */
class PriceRoundingIT extends AbstractIntegrationTest {

    @Autowired PriceRoundingService rounding;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void world() {
        jdbc.update("INSERT INTO currency (code, display_digits) VALUES ('USD', 2) "
            + "ON CONFLICT DO NOTHING");
        jdbc.update("""
            INSERT INTO price_rounding_rule
              (code, currency, strategy, rounding_mode, decimal_places, priority, status)
            VALUES ('USD-END-99', 'USD', 'END_99', 'HALF_UP', 2, 10, 'ACTIVE')
            """);
    }

    private BigDecimal round(String raw) {
        return rounding.round(new BigDecimal(raw), "USD", null).commerciallyRounded();
    }

    @Test
    @DisplayName("a round number takes the ending just below it")
    void round_number_goes_down() {
        assertThat(round("100.00"))
            .as("the whole point of .99 is to sit under the round number")
            .isEqualByComparingTo("99.99");
    }

    @Test
    @DisplayName("an amount past the midpoint takes the ending above")
    void past_the_midpoint_goes_up() {
        assertThat(round("100.60")).isEqualByComparingTo("100.99");
    }

    @Test
    @DisplayName("an amount already on an ending is left alone")
    void exact_ending_is_unchanged() {
        assertThat(round("99.99")).isEqualByComparingTo("99.99");
    }

    @Test
    @DisplayName("a tie settles in the shopper's favour")
    void a_tie_goes_to_the_lower_ending() {
        // 100.49 is exactly 0.50 from both 99.99 and 100.99. The resolver settles
        // equal-specificity prices in the shopper's favour; this matches it.
        assertThat(round("100.49")).isEqualByComparingTo("99.99");
    }

    @Test
    @DisplayName("an amount below the ending itself never goes negative")
    void below_the_ending_cannot_go_negative() {
        // The lower candidate here is -0.01. A price of minus one cent would flow
        // into a cart total and pay the customer to shop.
        assertThat(round("0.10")).isEqualByComparingTo("0.99");
        assertThat(round("0.00")).isGreaterThanOrEqualTo(BigDecimal.ZERO);
    }
}
