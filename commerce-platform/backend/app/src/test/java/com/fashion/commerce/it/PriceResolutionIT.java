package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/** Wave-1 parity: "price resolves correctly across the full dimensional matrix". */
class PriceResolutionIT extends AbstractIntegrationTest {

    @Autowired PriceRowRepository rows;
    @Autowired PriceResolver resolver;

    UUID variant, product, group, segment, store;

    @BeforeEach
    void setUp() {
        product = fixtures.product("KURTA-CHIKANKARI-001");
        variant = fixtures.variant(product, "KURTA-CHIKANKARI-001-NAVY-M");
        group   = fixtures.priceGroup("RETAIL-IN");
        segment = fixtures.segment("LOYALTY-GOLD");
        store   = fixtures.store("IN-WEB");
    }

    private PriceQuery query(int qty, Set<UUID> segments) {
        return new PriceQuery(variant, product, group, segments, store, "INR", qty, Instant.now());
    }

    @Test
    @DisplayName("SKU price beats style price beats group price")
    void specificity_ordering() {
        rows.save(PriceRow.forPriceGroup(group, "INR", new BigDecimal("2500")));
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("2000")));
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1800")));

        assertThat(resolver.resolve(query(1, Set.of())).orElseThrow().amount().amount())
            .isEqualByComparingTo("1800");
    }

    @Test
    @DisplayName("falls back to style price when the SKU has none")
    void falls_back_to_style() {
        rows.save(PriceRow.forProduct(product, "INR", new BigDecimal("2000")));
        assertThat(resolver.resolve(query(1, Set.of())).orElseThrow().amount().amount())
            .isEqualByComparingTo("2000");
    }

    @Test
    @DisplayName("segment price wins, but only for a member of that segment")
    void segment_targeting() {
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1800")));
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500")).segment(segment));

        assertThat(resolver.resolve(query(1, Set.of(segment))).orElseThrow().amount().amount())
            .isEqualByComparingTo("1500");
        // a non-member must never see the segment price
        assertThat(resolver.resolve(query(1, Set.of())).orElseThrow().amount().amount())
            .isEqualByComparingTo("1800");
    }

    @Test
    @DisplayName("quantity break applies at and above its threshold")
    void quantity_breaks() {
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("900")));
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("800")).minQty(3));

        assertThat(resolver.resolve(query(2, Set.of())).orElseThrow().amount().amount())
            .isEqualByComparingTo("900");
        assertThat(resolver.resolve(query(3, Set.of())).orElseThrow().amount().amount())
            .isEqualByComparingTo("800");
    }

    @Test
    @DisplayName("a sale window outside 'now' is ignored")
    void date_window() {
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1800")));
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("999"))
            .window(Instant.now().plus(1, ChronoUnit.DAYS), Instant.now().plus(7, ChronoUnit.DAYS)));

        assertThat(resolver.resolve(query(1, Set.of())).orElseThrow().amount().amount())
            .isEqualByComparingTo("1800");
    }

    @Test
    @DisplayName("MRP yields a strike-through and a discount percentage")
    void mrp_and_discount() {
        rows.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500"))
            .mrp(new BigDecimal("2000")));

        ResolvedPrice p = resolver.resolve(query(1, Set.of())).orElseThrow();
        assertThat(p.mrp().amount()).isEqualByComparingTo("2000");
        assertThat(p.discountPercent()).isEqualTo(25);
    }

    @Test
    @DisplayName("no matching row resolves to empty, not to zero")
    void no_price_is_empty() {
        assertThat(resolver.resolve(query(1, Set.of()))).isEmpty();
    }
}
