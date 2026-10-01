package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.MarketAssortmentService;
import com.fashion.commerce.catalog.api.ProductListingService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a market does and does not sell.
 *
 * <p>Assortment only subtracts. A {@code product_market} row can take a product
 * out of one country, never put one in that the store has not published — so a
 * misconfigured market can hide something that should have sold, which is
 * recoverable, but can never expose something unreleased, which is not.
 *
 * <p>Absence means available. That is what made the table adoptable: every
 * product stayed as visible as it was until somebody withdrew it somewhere
 * deliberately, and restoring deletes the row rather than flipping it back.
 */
class MarketAssortmentIT extends AbstractIntegrationTest {

    @Autowired MarketAssortmentService assortment;
    @Autowired ProductQueryService products;
    @Autowired ProductListingService listings;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID ukMarket;
    UUID productId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("ASSORT-STORE");
        categories.create("assort-cat");
        productId = fixtures.product("ASSORT-SHIRT");
        UUID sku = fixtures.variant(productId, "ASSORT-SHIRT-M");
        categories.assignProduct("ASSORT-SHIRT", "assort-cat");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(sku, "INR", new BigDecimal("1999"))));
        tx.executeWithoutResult(s -> publishing.publish("ASSORT-SHIRT", "ASSORT-STORE"));

        ukMarket = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('ASSORT-GB', 'UK', 'ACTIVE', 'GB', 'NONE', 'assort-gb') RETURNING id
            """, UUID.class);
    }

    private boolean listedInUk() {
        return listings.inCategoryForMarket("assort-cat", storeId, ukMarket, "INR", "en-IN",
                new com.fashion.commerce.catalog.api.ProductFilter(java.util.Map.of(), null, null, null),
                "newest", 0, 20)
            .items().stream().anyMatch(i -> i.code().equals("ASSORT-SHIRT"));
    }

    @Test
    @DisplayName("a product is in every market until somebody takes it out")
    void absence_means_available() {
        assertThat(listedInUk()).isTrue();
        assertThat(products.assortmentInMarket(ukMarket, 0, 20, "ASSORT-SHIRT").items())
            .singleElement()
            .satisfies(row -> assertThat(row.visible())
                .as("no product_market row at all, and still sold here")
                .isTrue());
    }

    @Test
    @DisplayName("withdrawing removes it from that market's listing")
    void withdrawing_hides_it_in_that_market() {
        assortment.withdraw("ASSORT-SHIRT", ukMarket, "merchandiser@example.com");

        assertThat(listedInUk())
            .as("the grid, its total and its facets share one definition of sellable")
            .isFalse();
        assertThat(products.assortmentInMarket(ukMarket, 0, 20, "ASSORT-SHIRT").items())
            .singleElement().satisfies(row -> assertThat(row.visible()).isFalse());
    }

    @Test
    @DisplayName("who withdrew it, and when, is recorded")
    void withdrawal_names_somebody() {
        assortment.withdraw("ASSORT-SHIRT", ukMarket, "merchandiser@example.com");

        // "Why is this missing in the UK" is asked weeks later, and the answer
        // has to name a person rather than shrug.
        assertThat(jdbc.queryForObject(
                "SELECT withdrawn_by FROM product_market WHERE product_id = ? AND market_id = ?",
                String.class, productId, ukMarket))
            .isEqualTo("merchandiser@example.com");
        assertThat(jdbc.queryForObject(
                "SELECT withdrawn_at IS NOT NULL FROM product_market WHERE product_id = ? AND market_id = ?",
                Boolean.class, productId, ukMarket)).isTrue();
    }

    @Test
    @DisplayName("restoring deletes the row rather than flipping it back")
    void restoring_removes_the_row() {
        assortment.withdraw("ASSORT-SHIRT", ukMarket, "merchandiser@example.com");
        assortment.restore("ASSORT-SHIRT", ukMarket);

        assertThat(listedInUk()).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM product_market WHERE product_id = ? AND market_id = ?",
                Integer.class, productId, ukMarket))
            .as("an available=true row would say the same thing a second way, "
              + "and the two would have to agree forever")
            .isZero();
    }

    @Test
    @DisplayName("withdrawal is per market, not global")
    void other_markets_are_untouched() {
        UUID auMarket = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('ASSORT-AU', 'AU', 'ACTIVE', 'AU', 'NONE', 'assort-au') RETURNING id
            """, UUID.class);
        assortment.withdraw("ASSORT-SHIRT", ukMarket, "merchandiser@example.com");

        assertThat(listings.inCategoryForMarket("assort-cat", storeId, auMarket, "INR", "en-IN",
                    new com.fashion.commerce.catalog.api.ProductFilter(java.util.Map.of(), null, null, null),
                    "newest", 0, 20)
                .items())
            .as("taking something out of the UK must not empty Australia")
            .isNotEmpty();
    }
}
