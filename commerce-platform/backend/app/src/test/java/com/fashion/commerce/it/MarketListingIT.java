package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductFilter;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.catalog.api.ProductListingService;
import com.fashion.commerce.catalog.api.ProductListItem;
import com.fashion.commerce.catalog.api.ProductPage;
import com.fashion.commerce.catalog.domain.ProductMarket;
import com.fashion.commerce.catalog.domain.ProductMarketId;
import com.fashion.commerce.catalog.persistence.ProductMarketRepository;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The grid, its total and its facets must agree with the product page.
 *
 * <p>Two ways they can disagree, and both were real until this change: a product
 * withdrawn in a market still appearing in that market's grid, and a listing
 * quoting the store-wide price while the product page quotes the market one.
 * The second is the worse of the two — a shopper who sees ₹2,999 in a grid and
 * ₹3,499 on the page has been misled, not merely inconvenienced.
 */
class MarketListingIT extends AbstractIntegrationTest {

    @Autowired ProductListingService listings;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired ProductMarketRepository productMarkets;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID keptProduct;
    UUID withdrawnProduct;
    UUID india;
    UUID uk;

    @BeforeEach
    void world() {
        storeId = fixtures.store("LIST-STORE");
        categories.create("list-cat");

        india = market("LST-IN", "IN");
        uk = market("LST-GB", "GB");

        keptProduct = publishedProduct("KEPT-SHIRT");
        withdrawnProduct = publishedProduct("GONE-SHIRT");

        // Withdrawn in the UK only.
        tx.executeWithoutResult(s -> {
            ProductMarket row = new ProductMarket(new ProductMarketId(withdrawnProduct, uk));
            row.withdraw("merch@example.com", Instant.now());
            productMarkets.save(row);
        });
    }

    private UUID market(String code, String country) {
        return jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
    }

    /**
     * A product that is visible, categorised and publicly priced.
     *
     * <p>Built through the same services CatalogBrowseIT uses rather than raw
     * SQL: publishing a product does more than write one row, and a fixture that
     * half-publishes produces an empty listing for reasons that look like a bug
     * in the query under test.
     */
    private UUID publishedProduct(String code) {
        UUID productId = fixtures.product(code);
        UUID variantId = fixtures.variant(productId, code + "-M");
        categories.assignProduct(code, "list-cat");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));
        publishing.publish(code, "LIST-STORE");
        return productId;
    }

    private ProductPage page(UUID marketId) {
        return listings.inCategoryForMarket("list-cat", storeId, marketId, "en-IN",
            ProductFilter.none(), "newest", 0, 24);
    }

    private ProductPage page(UUID marketId, String currency) {
        return listings.inCategoryForMarket("list-cat", storeId, marketId, currency, "en-IN",
            ProductFilter.none(), "newest", 0, 24);
    }

    private static BigDecimal priceFromOf(ProductPage page, String code) {
        return page.items().stream().filter(i -> i.code().equals(code)).findFirst()
            .map(ProductListItem::priceFrom)
            .orElseThrow(() -> new AssertionError(code + " is not in the listing"));
    }

    @Test
    @DisplayName("a withdrawn product leaves the grid and the total together")
    void withdrawal_removes_from_grid_and_count() {
        assertThat(page(india).items()).hasSize(2);
        assertThat(page(india).totalItems()).isEqualTo(2);

        ProductPage ukPage = page(uk);
        assertThat(ukPage.items()).hasSize(1);
        assertThat(ukPage.totalItems())
            .as("count and rows share one definition of sellable, so they cannot disagree")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("a listing quotes the market's price, not the store-wide one")
    void listing_price_matches_the_market() {
        UUID variantId = jdbc.queryForObject(
            "SELECT id FROM product_variant WHERE product_id = ? LIMIT 1", UUID.class, keptProduct);
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("3499")).market(india)));

        assertThat(priceFromOf(page(india), "KEPT-SHIRT"))
            .as("the grid must not show 2999 while the product page quotes 3499")
            .isEqualByComparingTo(new BigDecimal("3499"));
    }

    @Test
    @DisplayName("a listing resolves the requested currency instead of relabelling INR")
    void listing_price_matches_the_currency() {
        UUID variantId = jdbc.queryForObject(
            "SELECT id FROM product_variant WHERE product_id = ? LIMIT 1", UUID.class, keptProduct);
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "GBP", new BigDecimal("49")).market(uk)));

        assertThat(priceFromOf(page(uk, "GBP"), "KEPT-SHIRT"))
            .as("£49 is authored commercial data, not ₹2999 with a pound symbol")
            .isEqualByComparingTo(new BigDecimal("49"));
    }

    @Test
    @DisplayName("another market's price never sets this market's from-price")
    void market_prices_do_not_leak_into_listings() {
        UUID variantId = jdbc.queryForObject(
            "SELECT id FROM product_variant WHERE product_id = ? LIMIT 1", UUID.class, keptProduct);
        // A deliberately cheap India price that the UK must never see.
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("99")).market(india)));

        assertThat(priceFromOf(page(uk), "KEPT-SHIRT"))
            .isEqualByComparingTo(new BigDecimal("2999"));
    }

    @Test
    @DisplayName("a null market lists store-wide, exactly as before markets existed")
    void null_market_is_unchanged() {
        assertThat(page(null).items()).hasSize(2);
        assertThat(listings.inCategory("list-cat", storeId, "en-IN",
                ProductFilter.none(), "newest", 0, 24).items())
            .hasSize(2);
    }
}
