package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductListingService;
import com.fashion.commerce.catalog.api.ProductPage;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tiles for products a browser remembered, priced here and now.
 *
 * <p>"Recently viewed" used to be served from the browser's own copy of the
 * tile, price included. A product looked at in the USA kept its dollar amount
 * for good, so the rail showed $33.99 beside ₹2,999 in one row — and even in a
 * single country the stored figure went stale the moment somebody repriced it.
 *
 * <p>The browser is trusted to remember which products. What they cost is
 * resolved through the same sellable-and-priced definition a listing uses, so a
 * rail and a grid beside it cannot disagree.
 */
class ProductsByCodeIT extends AbstractIntegrationTest {

    @Autowired ProductListingService listings;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID indiaMarket;
    UUID usMarket;
    UUID saree;
    UUID kurta;

    @BeforeEach
    void world() {
        storeId = fixtures.store("RAIL-STORE");
        jdbc.update("INSERT INTO currency (code) VALUES ('USD') ON CONFLICT DO NOTHING");
        categories.create("rail-cat");

        saree = fixtures.product("RAIL-SAREE");
        kurta = fixtures.product("RAIL-KURTA");
        UUID sareeSku = fixtures.variant(saree, "RAIL-SAREE-M");
        UUID kurtaSku = fixtures.variant(kurta, "RAIL-KURTA-M");
        categories.assignProduct("RAIL-SAREE", "rail-cat");
        categories.assignProduct("RAIL-KURTA", "rail-cat");

        indiaMarket = market("RAIL-IN", "IN");
        usMarket = market("RAIL-US", "US");

        // Two commercial decisions, not one converted into the other.
        tx.executeWithoutResult(s -> {
            prices.save(PriceRow.forVariant(sareeSku, "INR", new BigDecimal("2999")).market(indiaMarket));
            prices.save(PriceRow.forVariant(sareeSku, "USD", new BigDecimal("35.99")).market(usMarket));
            prices.save(PriceRow.forVariant(kurtaSku, "INR", new BigDecimal("1499")).market(indiaMarket));
            prices.save(PriceRow.forVariant(kurtaSku, "USD", new BigDecimal("17.99")).market(usMarket));
        });
        tx.executeWithoutResult(s -> publishing.publish("RAIL-SAREE", "RAIL-STORE"));
        tx.executeWithoutResult(s -> publishing.publish("RAIL-KURTA", "RAIL-STORE"));
    }

    private UUID market(String code, String country) {
        return jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', lower(?)) RETURNING id
            """, UUID.class, code, code, country, code);
    }

    @Test
    @DisplayName("the same codes price differently in different markets")
    void codes_are_priced_for_the_requested_market() {
        ProductPage india = listings.byCodes(List.of("RAIL-SAREE", "RAIL-KURTA"),
            storeId, indiaMarket, "INR", "en-IN");
        ProductPage usa = listings.byCodes(List.of("RAIL-SAREE", "RAIL-KURTA"),
            storeId, usMarket, "USD", "en-US");

        assertThat(india.items()).extracting(i -> i.priceFrom().toPlainString())
            .containsExactly("2999.0000", "1499.0000");
        assertThat(usa.items()).extracting(i -> i.priceFrom().toPlainString())
            .as("the US rail shows US prices, not Indian ones wearing a dollar sign")
            .containsExactly("35.9900", "17.9900");
    }

    @Test
    @DisplayName("order follows the codes given, because that order is recency")
    void order_follows_the_request() {
        assertThat(listings.byCodes(List.of("RAIL-KURTA", "RAIL-SAREE"),
                storeId, indiaMarket, "INR", "en-IN").items())
            .extracting(i -> i.code()).containsExactly("RAIL-KURTA", "RAIL-SAREE");

        assertThat(listings.byCodes(List.of("RAIL-SAREE", "RAIL-KURTA"),
                storeId, indiaMarket, "INR", "en-IN").items())
            .extracting(i -> i.code()).containsExactly("RAIL-SAREE", "RAIL-KURTA");
    }

    @Test
    @DisplayName("a product with no price in this currency simply is not in the rail")
    void unpriced_here_is_absent_rather_than_zero() {
        UUID orphan = fixtures.product("RAIL-ORPHAN");
        fixtures.variant(orphan, "RAIL-ORPHAN-M");
        categories.assignProduct("RAIL-ORPHAN", "rail-cat");
        tx.executeWithoutResult(s -> publishing.publish("RAIL-ORPHAN", "RAIL-STORE"));

        assertThat(listings.byCodes(List.of("RAIL-SAREE", "RAIL-ORPHAN"),
                storeId, usMarket, "USD", "en-US").items())
            .as("a tile with no price is worse than no tile; it must not read as free")
            .extracting(i -> i.code()).containsExactly("RAIL-SAREE");
    }

    @Test
    @DisplayName("an unknown code is ignored, not an error")
    void unknown_codes_are_ignored() {
        assertThat(listings.byCodes(List.of("RAIL-SAREE", "NO-SUCH-PRODUCT"),
                storeId, indiaMarket, "INR", "en-IN").items())
            .extracting(i -> i.code()).containsExactly("RAIL-SAREE");
    }

    @Test
    @DisplayName("an empty request is an empty page, not a full catalogue")
    void empty_request_returns_nothing() {
        assertThat(listings.byCodes(List.of(), storeId, indiaMarket, "INR", "en-IN").items())
            .isEmpty();
    }
}
