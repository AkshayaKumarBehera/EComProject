package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.tax.api.TaxBreakdown;
import com.fashion.commerce.tax.api.TaxCalculator;
import com.fashion.commerce.tax.domain.TaxRate;
import com.fashion.commerce.tax.persistence.TaxRateRepository;
import com.fashion.commerce.shared.money.Money;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wave-1 parity: "GST computes correctly across the ₹1,000 apparel threshold".
 * The boundary is the whole point — at exactly ₹1,000 the LOWER rate applies,
 * so the threshold must be exclusive. An inclusive bound overtaxes every
 * item priced at exactly ₹1,000, which is a very common price point.
 */
class GstThresholdIT extends AbstractIntegrationTest {

    @Autowired TaxRateRepository rates;
    @Autowired TaxCalculator tax;

    UUID apparel;

    @BeforeEach
    void setUp() {
        apparel = fixtures.taxClass("GST-APPAREL");
        Instant from = Instant.now().minus(365, ChronoUnit.DAYS);
        rates.save(new TaxRate(apparel, new BigDecimal("0.0500"), BigDecimal.ZERO, from));
        rates.save(new TaxRate(apparel, new BigDecimal("0.1200"), new BigDecimal("1000"), from));
    }

    private BigDecimal rateFor(String amount) {
        return tax.onGrossLine(apparel, Money.of(amount, "INR"),
            new TaxCalculator.Destination("IN", null), Instant.now()).rate();
    }

    @Test
    @DisplayName("below the threshold uses the lower rate")
    void below_threshold() {
        assertThat(rateFor("999.00")).isEqualByComparingTo("0.0500");
    }

    @Test
    @DisplayName("EXACTLY at the threshold still uses the lower rate")
    void at_threshold() {
        assertThat(rateFor("1000.00")).isEqualByComparingTo("0.0500");
    }

    @Test
    @DisplayName("above the threshold uses the higher rate")
    void above_threshold() {
        assertThat(rateFor("1000.01")).isEqualByComparingTo("0.1200");
        assertThat(rateFor("2500.00")).isEqualByComparingTo("0.1200");
    }

    @Test
    @DisplayName("tax is extracted from a gross price, and net + tax == gross")
    void extracts_from_gross() {
        TaxBreakdown b = tax.onGrossLine(apparel, Money.of("1120.00", "INR"),
            new TaxCalculator.Destination("IN", null), Instant.now());
        assertThat(b.rate()).isEqualByComparingTo("0.1200");
        assertThat(b.net().amount()).isEqualByComparingTo("1000.00");
        assertThat(b.tax().amount()).isEqualByComparingTo("120.00");
        assertThat(b.net().plus(b.tax()).amount()).isEqualByComparingTo(b.gross().amount());
    }

    @Test
    @DisplayName("an unknown tax class is zero-rated rather than throwing")
    void unknown_class_is_zero_rated() {
        TaxBreakdown b = tax.onGrossLine(UUID.randomUUID(), Money.of("500", "INR"),
            new TaxCalculator.Destination("IN", null), Instant.now());
        assertThat(b.rate()).isEqualByComparingTo("0");
        assertThat(b.tax().amount()).isEqualByComparingTo("0.00");
    }
}
