package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.PriceQuery;
import com.fashion.commerce.pricing.api.PriceResolver;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * §16's requirement, exactly: one SKU, three markets, three commercial figures.
 *
 * <pre>
 *   LINEN-BLUE-M   IN + INR = 3499
 *                  US + USD =   59
 *                  GB + GBP =   49
 * </pre>
 *
 * <p>Not one number converted three ways. Conversion lands on figures no
 * merchandiser chose and moves with the FX rate between the moment a shopper
 * sees a price and the moment they pay it.
 */
class MarketPricingIT extends AbstractIntegrationTest {

    @Autowired PriceResolver prices;
    @Autowired PriceRowRepository rows;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID variantId;
    UUID india;
    UUID usa;
    UUID uk;

    @BeforeEach
    void world() {
        storeId = fixtures.store("LINEN-STORE");
        UUID product = fixtures.product("LINEN");
        variantId = fixtures.variant(product, "LINEN-BLUE-M");

        jdbc.update("INSERT INTO currency (code) VALUES ('USD') ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO currency (code) VALUES ('GBP') ON CONFLICT DO NOTHING");

        india = market("LIN-IN", "IN");
        usa   = market("LIN-US", "US");
        uk    = market("LIN-GB", "GB");
    }

    private UUID market(String code, String country) {
        return jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
    }

    private void price(UUID marketId, String currency, String amount) {
        tx.executeWithoutResult(s -> rows.save(
            PriceRow.forVariant(variantId, currency, new BigDecimal(amount)).market(marketId)));
    }

    private BigDecimal resolve(UUID marketId, String currency) {
        return prices.resolve(new PriceQuery(variantId, null, null, Set.of(),
                storeId, marketId, currency, 1, Instant.now()))
            .orElseThrow(() -> new AssertionError("no price for " + currency))
            .amount().amount();
    }

    @Test
    @DisplayName("one SKU carries a different commercial price in each market")
    void market_specific_prices() {
        price(india, "INR", "3499");
        price(usa,   "USD", "59");
        price(uk,    "GBP", "49");

        assertThat(resolve(india, "INR")).isEqualByComparingTo("3499");
        assertThat(resolve(usa,   "USD")).isEqualByComparingTo("59");
        assertThat(resolve(uk,    "GBP")).isEqualByComparingTo("49");
    }

    @Test
    @DisplayName("a market price beats a store-wide price for the same SKU")
    void market_price_outranks_store_price() {
        tx.executeWithoutResult(s -> rows.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));
        price(india, "INR", "3499");

        assertThat(resolve(india, "INR"))
            .as("the market names where the shopper is buying, which is the narrower statement")
            .isEqualByComparingTo("3499");
    }

    @Test
    @DisplayName("a market with no price of its own falls back rather than going unpriced")
    void store_price_is_the_fallback() {
        tx.executeWithoutResult(s -> rows.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));

        assertThat(resolve(india, "INR"))
            .as("adopting a market must not require restating every existing price first")
            .isEqualByComparingTo("2999");
    }

    @Test
    @DisplayName("one market's price is invisible to another")
    void market_prices_do_not_leak() {
        price(india, "INR", "3499");

        // The UK market asking in INR finds nothing: India's figure is India's.
        assertThat(prices.resolve(new PriceQuery(variantId, null, null, Set.of(),
                storeId, uk, "INR", 1, Instant.now())))
            .isEmpty();
    }

    @Test
    @DisplayName("a request with no market still resolves store-wide prices")
    void legacy_queries_are_unaffected() {
        tx.executeWithoutResult(s -> rows.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));
        price(india, "INR", "3499");

        assertThat(prices.resolve(new PriceQuery(variantId, null, null, Set.of(),
                storeId, "INR", 1, Instant.now()))
                .orElseThrow().amount().amount())
            .as("the pre-market constructor must keep meaning what it meant")
            .isEqualByComparingTo("2999");
    }

    @Test
    @DisplayName("two markets may hold the same currency at different figures")
    void same_currency_different_markets() {
        // A euro-zone style case: same currency, separate commercial decisions.
        price(usa, "USD", "59");
        price(uk,  "USD", "65");

        assertThat(resolve(usa, "USD")).isEqualByComparingTo("59");
        assertThat(resolve(uk,  "USD")).isEqualByComparingTo("65");
    }
}
