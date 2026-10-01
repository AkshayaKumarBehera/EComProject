package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.catalog.domain.ProductMarket;
import com.fashion.commerce.catalog.domain.ProductMarketId;
import com.fashion.commerce.catalog.persistence.ProductMarketRepository;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartMarketChangeService;
import com.fashion.commerce.sales.api.CartMarketChangeService.LineOutcome;
import com.fashion.commerce.sales.api.CartMarketChangeService.MarketChangeResult;
import com.fashion.commerce.sales.api.CartContext;
import com.fashion.commerce.sales.api.CartService;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * §24: switching market must never silently reuse a cart.
 *
 * <p>A cart is priced, stocked and discounted against one market. Switching
 * invalidates all three at once, and the failure this guards against is a
 * shopper carrying an Indian price to a UK checkout.
 *
 * <p>Nothing is deleted. A line that cannot survive the move is flagged and
 * returned, because a cart that quietly loses items is worse than one that
 * refuses to move: the shopper reaches checkout believing they are buying
 * something that is no longer there.
 */
class CartMarketChangeIT extends AbstractIntegrationTest {

    @Autowired CartMarketChangeService marketChanges;
    @Autowired CartService carts;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired ProductMarketRepository productMarkets;
    @Autowired PriceRowRepository prices;
    @Autowired StockLevelRepository stock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;
    UUID warehouse;
    UUID shirt;
    UUID shirtVariant;
    UUID indiaWm;
    UUID ukWm;
    UUID indiaMarket;
    UUID ukMarket;
    UUID cartId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CART-STORE");
        jdbc.update("INSERT INTO currency (code) VALUES ('GBP') ON CONFLICT DO NOTHING");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'CART-WEB', 'Cart Web', 'cart.example.com',
                    'https://cart.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);

        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, ships_orders,
                                   sourcing_enabled, active)
            VALUES ('CART-DC','CART-DC','DISTRIBUTION_CENTER','19', true, true, true) RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,100)",
            storeId, warehouse);

        categories.create("cart-cat");
        shirt = fixtures.product("CART-SHIRT");
        shirtVariant = fixtures.variant(shirt, "CART-SHIRT-M");
        categories.assignProduct("CART-SHIRT", "cart-cat");
        tx.executeWithoutResult(s -> stock.save(new StockLevel(shirtVariant, warehouse, 10)));
        tx.executeWithoutResult(s -> publishing.publish("CART-SHIRT", "CART-STORE"));

        indiaMarket = market("CRT-IN", "IN");
        ukMarket = market("CRT-GB", "GB");
        indiaWm = websiteMarket(indiaMarket, "INR", true);
        ukWm = websiteMarket(ukMarket, "GBP", false);

        // ₹3,499 in India, £49 in the UK — two commercial decisions.
        price(indiaMarket, "INR", "3499");
        price(ukMarket, "GBP", "49");

        // Created through the real path, context and all. Setting the market with
        // raw SQL afterwards would test a state production never produces.
        cartId = carts.create(storeId, "INR", "en-IN",
            new CartContext(websiteId, indiaMarket, indiaWm, null, "IN")).id();
        carts.addEntry(cartId, shirtVariant, 1);
    }

    private UUID market(String code, String country) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,?,true)",
            id, country);
        return id;
    }

    private UUID websiteMarket(UUID marketId, String currency, boolean isDefault) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default, default_currency)
            VALUES (?, ?, 'ACTIVE', ?, ?) RETURNING id
            """, UUID.class, websiteId, marketId, isDefault, currency);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, ?, true, true)
            """, id, currency);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, id);
        return id;
    }

    private void price(UUID marketId, String currency, String amount) {
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(shirtVariant, currency, new BigDecimal(amount)).market(marketId)));
    }

    @Test
    @DisplayName("moving market reprices the cart and reports what changed")
    void market_change_reprices() {
        MarketChangeResult result = marketChanges.changeMarket(cartId, ukWm);

        assertThat(result.fromMarketCode()).isEqualTo("CRT-IN");
        assertThat(result.toMarketCode()).isEqualTo("CRT-GB");
        assertThat(result.fromCurrency()).isEqualTo("INR");
        assertThat(result.toCurrency()).isEqualTo("GBP");

        assertThat(result.changes()).singleElement()
            .satisfies(change -> {
                assertThat(change.outcome()).isEqualTo(LineOutcome.REPRICED);
                assertThat(change.previousAmount()).isEqualByComparingTo("3499");
                assertThat(change.newAmount())
                    .as("£49, not a converted ₹3,499 — the UK figure somebody actually chose")
                    .isEqualByComparingTo("49");
            });
        assertThat(result.requiresConfirmation()).isTrue();
    }

    @Test
    @DisplayName("a product withdrawn in the target market is flagged, never removed")
    void withdrawn_product_is_flagged_not_dropped() {
        tx.executeWithoutResult(s -> {
            ProductMarket row = new ProductMarket(new ProductMarketId(shirt, ukMarket));
            row.withdraw("merch@example.com", Instant.now());
            productMarkets.save(row);
        });

        MarketChangeResult result = marketChanges.changeMarket(cartId, ukWm);

        assertThat(result.problems()).singleElement()
            .satisfies(p -> assertThat(p.outcome()).isEqualTo(LineOutcome.UNAVAILABLE));
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM cart_entry WHERE cart_id = ?", Long.class, cartId))
            .as("the line stays so the shopper can see what they are losing")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("stock the target market cannot source fails the line")
    void unsourceable_stock_fails_the_line() {
        // The UK sources from nowhere this store holds stock.
        UUID other = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, ships_orders,
                                   sourcing_enabled, active)
            VALUES ('CART-UK-DC','CART-UK-DC','DISTRIBUTION_CENTER','19', true, true, true)
            RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,50)",
            storeId, other);
        jdbc.update("""
            INSERT INTO website_market_warehouse (website_market_id, warehouse_id, enabled,
                                                  fulfillment_priority)
            VALUES (?, ?, true, 10)
            """, ukWm, other);

        MarketChangeResult result = marketChanges.changeMarket(cartId, ukWm);

        assertThat(result.problems()).singleElement()
            .satisfies(p -> {
                assertThat(p.outcome()).isEqualTo(LineOutcome.OUT_OF_STOCK);
                assertThat(p.availableQuantity()).isZero();
            });
    }

    @Test
    @DisplayName("the cart records the market it moved to")
    void cart_records_its_new_market() {
        marketChanges.changeMarket(cartId, ukWm);

        assertThat(jdbc.queryForObject(
            "SELECT market_id FROM cart WHERE id = ?", UUID.class, cartId)).isEqualTo(ukMarket);
        assertThat(jdbc.queryForObject(
            "SELECT currency FROM cart WHERE id = ?", String.class, cartId)).isEqualTo("GBP");
        assertThat(jdbc.queryForObject(
            "SELECT calculated FROM cart WHERE id = ?", Boolean.class, cartId))
            .as("a moved cart is not a calculated cart")
            .isFalse();
    }

    @Test
    @DisplayName("moving country inside one market updates the cart context")
    void country_change_inside_market_updates_cart() {
        jdbc.update("""
            INSERT INTO market_country (market_id, country_code, is_default)
            VALUES (?, 'SG', false)
            """, indiaMarket);

        MarketChangeResult result = marketChanges.changeMarket(cartId, indiaWm, "SG", "INR");

        assertThat(result.toMarketCode()).isEqualTo("CRT-IN");
        assertThat(jdbc.queryForObject(
            "SELECT country FROM cart WHERE id = ?", String.class, cartId)).isEqualTo("SG");
        assertThat(jdbc.queryForObject(
            "SELECT calculated FROM cart WHERE id = ?", Boolean.class, cartId)).isFalse();
    }

    @Test
    @DisplayName("a mismatch is detectable before checkout, not after the money moves")
    void mismatch_is_detectable() {
        assertThat(marketChanges.needsMarketChange(cartId, indiaWm)).isFalse();
        assertThat(marketChanges.needsMarketChange(cartId, ukWm)).isTrue();
    }

    @Test
    @DisplayName("a cart cannot be moved to a market its own website does not serve")
    void foreign_market_is_refused() {
        UUID otherStore = fixtures.store("CART-OTHER");
        UUID otherWebsite = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'CART-WEB-2', 'Other', 'cart2.example.com',
                    'https://cart2.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, otherStore);
        UUID foreignMarket = market("CRT-XX", "US");
        UUID foreignWm = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, default_currency)
            VALUES (?, ?, 'ACTIVE', 'INR') RETURNING id
            """, UUID.class, otherWebsite, foreignMarket);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, 'INR', true, true)
            """, foreignWm);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, foreignWm);

        assertThatThrownBy(() -> marketChanges.changeMarket(cartId, foreignWm))
            .hasMessageContaining("not served by this cart's website");
    }

    @Test
    @DisplayName("a cart is born knowing its market, not bound to one afterwards")
    void cart_records_its_market_at_creation() {
        UUID fresh = carts.create(storeId, "INR", "en-IN",
            new CartContext(websiteId, indiaMarket, indiaWm, null, "IN")).id();

        assertThat(jdbc.queryForObject("SELECT market_id FROM cart WHERE id = ?", UUID.class, fresh))
            .isEqualTo(indiaMarket);
        assertThat(jdbc.queryForObject("SELECT website_market_id FROM cart WHERE id = ?",
            UUID.class, fresh)).isEqualTo(indiaWm);
        assertThat(marketChanges.needsMarketChange(fresh, indiaWm))
            .as("a cart created in a market is already in it")
            .isFalse();
    }

    @Test
    @DisplayName("a cart with no market still prices store-wide, so the legacy path keeps working")
    void market_less_cart_is_supported() {
        // A store-wide price, the shape every catalogue had before markets.
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(shirtVariant, "INR", new BigDecimal("2999")).store(storeId)));

        UUID legacy = carts.create(storeId, "INR", "en-IN", CartContext.NONE).id();
        carts.addEntry(legacy, shirtVariant, 1);

        assertThat(jdbc.queryForObject("SELECT market_id FROM cart WHERE id = ?", UUID.class, legacy))
            .as("no market resolved is a supported contract, not a failure")
            .isNull();
        assertThat(jdbc.queryForObject("SELECT subtotal FROM cart WHERE id = ?",
            BigDecimal.class, legacy)).isEqualByComparingTo("2999");
    }

    @Test
    @DisplayName("a moved cart holds the new market's amounts, not the old ones relabelled")
    void moved_cart_is_repriced_not_just_relabelled() {
        assertThat(jdbc.queryForObject("SELECT subtotal FROM cart WHERE id = ?",
                BigDecimal.class, cartId))
            .as("priced in India to begin with")
            .isEqualByComparingTo("3499");

        marketChanges.changeMarket(cartId, ukWm);

        // The bug this pins: moveToMarket swapped the currency to GBP and left
        // the Indian amounts in place, so the cart read "GBP 3,499" when the UK
        // price is £49. Placement refused it, so nobody could buy at that
        // figure — but the shopper was shown it.
        assertThat(jdbc.queryForObject("SELECT currency FROM cart WHERE id = ?",
                String.class, cartId)).isEqualTo("GBP");
        assertThat(jdbc.queryForObject("SELECT subtotal FROM cart WHERE id = ?",
                BigDecimal.class, cartId))
            .as("£49, not ₹3,499 wearing a pound sign")
            .isEqualByComparingTo("49");
        assertThat(jdbc.queryForObject("SELECT base_unit_price FROM cart_entry WHERE cart_id = ?",
                BigDecimal.class, cartId))
            .isEqualByComparingTo("49");

        assertThat(jdbc.queryForObject("SELECT calculated FROM cart WHERE id = ?",
                Boolean.class, cartId))
            .as("honest amounts must not cost us the confirmation gate")
            .isFalse();
    }
}
