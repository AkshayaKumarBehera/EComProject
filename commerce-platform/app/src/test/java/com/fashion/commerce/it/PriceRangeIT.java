package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/** Wave-1 parity: the "from ₹X" style rollup shown on every listing tile. */
class PriceRangeIT extends AbstractIntegrationTest {

    @Autowired PriceRowRepository rows;
    @Autowired PriceRangeService ranges;

    UUID product, small, medium, large;

    @BeforeEach
    void style() {
        product = fixtures.product("KURTA-001");
        small  = fixtures.variant(product, "KURTA-001-S");
        medium = fixtures.variant(product, "KURTA-001-M");
        large  = fixtures.variant(product, "KURTA-001-XXL");
    }

    private PriceQuery template() {
        return new PriceQuery(null, product, null, Set.of(), null, "INR", 1, Instant.now());
    }

    @Test
    @DisplayName("uniform pricing yields a single price, not a range")
    void uniform_pricing_does_not_vary() {
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("1299")));

        PriceRange range = ranges.rangeFor(template(), List.of(small, medium, large)).orElseThrow();

        assertThat(range.varies()).isFalse();
        assertThat(range.from()).isEqualByComparingTo("1299");
        assertThat(range.to()).isEqualByComparingTo("1299");
    }

    @Test
    @DisplayName("a size surcharge produces a range starting at the cheapest SKU")
    void surcharge_produces_a_range() {
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("1299")));
        rows.save(PriceRow.forVariant(large, "INR", new BigDecimal("1499")));   // XXL surcharge

        PriceRange range = ranges.rangeFor(template(), List.of(small, medium, large)).orElseThrow();

        assertThat(range.varies()).isTrue();
        assertThat(range.from()).isEqualByComparingTo("1299");
        assertThat(range.to()).isEqualByComparingTo("1499");
    }

    @Test
    @DisplayName("the range reflects resolved prices, not the cheapest row on file")
    void range_respects_resolution_rules() {
        // A tempting MIN(amount) over price_row would return 499 — but that row is
        // targeted at a segment this query is not a member of, so no customer here
        // can be charged it. Advertising "from ₹499" would be false.
        UUID insiders = fixtures.segment("INSIDERS");
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("1299")));
        rows.save(PriceRow.forVariant(small, "INR", new BigDecimal("499")).segment(insiders));

        PriceRange range = ranges.rangeFor(template(), List.of(small, medium, large)).orElseThrow();

        assertThat(range.from())
            .as("the segment-only price must not leak into the public range")
            .isEqualByComparingTo("1299");
    }

    @Test
    @DisplayName("a segment member does see the lower price in the range")
    void segment_member_sees_their_range() {
        UUID insiders = fixtures.segment("INSIDERS");
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("1299")));
        rows.save(PriceRow.forVariant(small, "INR", new BigDecimal("499")).segment(insiders));

        PriceQuery asMember = new PriceQuery(
            null, product, null, Set.of(insiders), null, "INR", 1, Instant.now());

        assertThat(ranges.rangeFor(asMember, List.of(small, medium, large))
            .orElseThrow().from()).isEqualByComparingTo("499");
    }

    @Test
    @DisplayName("the strike-through is the highest MRP in the style")
    void highest_mrp_backs_the_strike_through() {
        rows.save(PriceRow.forVariant(small, "INR", new BigDecimal("1299"))
            .mrp(new BigDecimal("1799")));
        rows.save(PriceRow.forVariant(large, "INR", new BigDecimal("1499"))
            .mrp(new BigDecimal("2199")));
        rows.save(PriceRow.forVariant(medium, "INR", new BigDecimal("1299"))
            .mrp(new BigDecimal("1799")));

        PriceRange range = ranges.rangeFor(template(), List.of(small, medium, large)).orElseThrow();
        assertThat(range.highestMrp()).isEqualByComparingTo("2199");
    }

    @Test
    @DisplayName("a style with no priced variant resolves to empty, not to zero")
    void unpriced_style_is_empty() {
        assertThat(ranges.rangeFor(template(), List.of(small, medium, large))).isEmpty();
    }

    @Test
    @DisplayName("a style with no variants falls back to its style-level price")
    void no_variants_falls_back_to_style_price() {
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("899")));

        PriceRange range = ranges.rangeFor(template(), List.of()).orElseThrow();
        assertThat(range.from()).isEqualByComparingTo("899");
        assertThat(range.varies()).isFalse();
    }
}
