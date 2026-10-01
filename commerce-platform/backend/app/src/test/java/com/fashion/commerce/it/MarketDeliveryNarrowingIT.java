package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.sales.api.CheckoutOptionsService;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A market that narrows its delivery methods must narrow them at checkout too.
 *
 * <p>Before this, only {@code storeModes} — the "what does this site support"
 * descriptor — applied the market override. The cart quoted, priced and accepted
 * delivery straight from the store's ladder, so a market that had switched
 * express off still sold express: hidden in the list, available to anyone who
 * posted the code.
 */
class MarketDeliveryNarrowingIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired CheckoutOptionsService options;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, websiteId, websiteMarketId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("MDN-STORE");
        UUID product = fixtures.product("MDN-KURTA");
        variant = fixtures.variant(product, "MDN-KURTA-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("500"))));

        ladder("mdn-standard", "99");
        ladder("mdn-express", "199");

        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'MDN-WEB', 'Narrowing Web', 'mdn.example.com', 'https://mdn.example.com',
                    'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('MDN-MKT', 'Narrowing Market', 'ACTIVE', 'IN', 'NONE', 'mdn') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            marketId);
        websiteMarketId = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', true) RETURNING id
            """, UUID.class, websiteId, marketId);
    }

    private void ladder(String modeCode, String cost) {
        jdbc.update("INSERT INTO delivery_mode (code) VALUES (?) ON CONFLICT (code) DO NOTHING",
            modeCode);
        jdbc.update("""
            INSERT INTO delivery_cost (delivery_mode_id, store_id, currency, min_order_value, cost)
            SELECT id, ?, 'INR', 0, CAST(? AS numeric) FROM delivery_mode WHERE code = ?
            """, storeId, cost, modeCode);
    }

    /** Switches the market to only one mode — the narrowing this test is about. */
    private void marketOffersOnly(String modeCode) {
        jdbc.update("""
            INSERT INTO website_market_delivery_method
                   (website_market_id, delivery_mode_id, enabled, display_order)
            SELECT ?, id, true, 1 FROM delivery_mode WHERE code = ?
            """, websiteMarketId, modeCode);
    }

    private CartView cartInMarket() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        jdbc.update("UPDATE cart SET website_id = ?, website_market_id = ? WHERE id = ?",
            websiteId, websiteMarketId, cart.id());
        carts.addEntry(cart.id(), variant, 1);
        return carts.get(cart.id());
    }

    @Test
    @DisplayName("with no override the cart sees every mode the store sells")
    void no_override_offers_everything() {
        CartView cart = cartInMarket();

        assertThat(options.deliveryOptions(cart.id()))
            .extracting(o -> o.code())
            .contains("mdn-standard", "mdn-express");
    }

    @Test
    @DisplayName("a market that offers one mode does not quote the other")
    void an_override_narrows_the_quote() {
        marketOffersOnly("mdn-standard");
        CartView cart = cartInMarket();

        assertThat(options.deliveryOptions(cart.id()))
            .extracting(o -> o.code())
            .containsExactly("mdn-standard");
    }

    @Test
    @DisplayName("a mode the market does not offer cannot be chosen by naming it")
    void a_hidden_mode_cannot_be_selected() {
        marketOffersOnly("mdn-standard");
        CartView cart = cartInMarket();

        // The list no longer shows express. This is the half that matters: a
        // client posting the code directly must be refused too, or the narrowing
        // is decoration over an API that still sells it.
        assertThatThrownBy(() -> carts.setDeliveryMode(cart.id(), "mdn-express"))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("the mode the market does offer is still selectable and priced")
    void the_offered_mode_still_works() {
        marketOffersOnly("mdn-standard");
        CartView cart = cartInMarket();

        CartView chosen = carts.setDeliveryMode(cart.id(), "mdn-standard");

        assertThat(chosen.deliveryCost())
            .as("narrowing must not break the mode that survived it")
            .isEqualByComparingTo("99");
    }
}
