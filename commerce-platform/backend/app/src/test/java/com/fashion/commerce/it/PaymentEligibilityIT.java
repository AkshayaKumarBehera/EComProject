package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.sales.api.CheckoutOptionsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.PaymentEligibilityService;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService;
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
 * A market's payment configuration, enforced where money is actually committed.
 *
 * <p>Two models ran side by side and never met: the cart accepted
 * {@code PREPAID} or {@code COD} from a hard-coded pair, while the WebsiteMarket
 * configured merchant accounts nobody consulted at checkout. A market could
 * restrict its gateways and the cart would go on taking any type — configuration
 * that reads as enforced and is not.
 */
class PaymentEligibilityIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired CheckoutOptionsService options;
    @Autowired PaymentEligibilityService eligibility;
    @Autowired WebsiteMarketConfigurationService configuration;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, websiteId, websiteMarketId, variant, merchantAccount;

    @BeforeEach
    void world() {
        storeId = fixtures.store("PAY-ELIG");
        UUID product = fixtures.product("PAY-KURTA");
        variant = fixtures.variant(product, "PAY-KURTA-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("500"))));

        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'PAY-WEB', 'Pay Web', 'pay.example.com', 'https://pay.example.com',
                    'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('PAY-MKT', 'Pay Market', 'ACTIVE', 'IN', 'NONE', 'pay') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            marketId);
        websiteMarketId = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', true) RETURNING id
            """, UUID.class, websiteId, marketId);

        // A gateway the website can reach, so prepaid methods are possible at
        // all. Created here rather than looked up: TestFixtures truncates
        // merchant_account, so a lookup finds nothing and every test fails in
        // setup rather than on its own assertion.
        UUID legalEntity = jdbc.queryForObject("""
            INSERT INTO legal_entity (code, legal_name) VALUES ('PAY-ELIG-LE', 'Pay Elig Ltd')
             ON CONFLICT (code) DO UPDATE SET legal_name = EXCLUDED.legal_name RETURNING id
            """, UUID.class);
        merchantAccount = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id, active)
            VALUES (?, 'stub', 'acct_pay_elig', true) RETURNING id
            """, UUID.class, legalEntity);
        jdbc.update("""
            INSERT INTO website_payment_method (website_id, merchant_account_id, enabled, display_order)
            VALUES (?, ?, true, 1) ON CONFLICT DO NOTHING
            """, websiteId, merchantAccount);
        jdbc.update("""
            INSERT INTO store_merchant_account
                   (store_id, merchant_account_id, priority, method_types, active)
            VALUES (?, ?, 0, ARRAY['CARD','UPI','NET_BANKING'], true)
            ON CONFLICT (store_id, merchant_account_id) DO NOTHING
            """, storeId, merchantAccount);

        jdbc.update("UPDATE store SET cod_enabled = true, cod_surcharge = 49, "
            + "cod_max_order_value = 5000 WHERE id = ?", storeId);
        evictCaches();
    }

    /** Restricts the market to exactly these methods. */
    private void marketOffersOnly(String... methods) {
        jdbc.update("DELETE FROM website_market_payment_option WHERE website_market_id = ?",
            websiteMarketId);
        int order = 0;
        for (String method : methods) {
            jdbc.update("""
                INSERT INTO website_market_payment_option
                       (website_market_id, method, enabled, display_order)
                VALUES (?, ?, true, ?)
                """, websiteMarketId, method, order++);
        }
    }

    private CartView cartInMarket() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        jdbc.update("UPDATE cart SET website_id = ?, website_market_id = ? WHERE id = ?",
            websiteId, websiteMarketId, cart.id());
        carts.addEntry(cart.id(), variant, 1);
        return carts.get(cart.id());
    }

    @Test
    @DisplayName("with no override the market offers what the store can actually take")
    void no_override_offers_store_capability() {
        assertThat(eligibility.availableFor(storeId, websiteId, websiteMarketId))
            .extracting(PaymentEligibilityService.PaymentOption::method)
            // COD from store policy; the prepaid methods because a gateway is reachable.
            .contains("COD", "CARD", "UPI", "NET_BANKING");
    }

    @Test
    @DisplayName("a market that offers only UPI refuses a card at the cart boundary")
    void an_unoffered_method_is_refused() {
        marketOffersOnly("UPI");
        CartView cart = cartInMarket();

        assertThatThrownBy(() -> carts.setPaymentMethod(cart.id(), "CARD"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not available here");
    }

    @Test
    @DisplayName("the method the market does offer is still selectable")
    void an_offered_method_is_accepted() {
        marketOffersOnly("UPI");
        CartView cart = cartInMarket();

        assertThat(carts.setPaymentMethod(cart.id(), "UPI")).isNotNull();
    }

    @Test
    @DisplayName("checkout renders exactly what the cart will accept")
    void the_rendered_list_matches_the_enforced_list() {
        marketOffersOnly("COD", "UPI");
        CartView cart = cartInMarket();

        assertThat(options.paymentOptions(cart.id()))
            .extracting(o -> o.method())
            .as("rendering one list and validating against another is how checkout "
                + "offers a method that is then refused on submit")
            .containsExactlyInAnyOrder("COD", "UPI");
    }

    @Test
    @DisplayName("a market that withdraws a method after selection blocks the order")
    void configuration_change_after_selection_is_caught() {
        marketOffersOnly("COD", "UPI");
        CartView cart = cartInMarket();
        carts.setPaymentMethod(cart.id(), "UPI");

        // The shopper chose UPI legitimately; the market stopped offering it
        // while they were filling in an address. Re-checking at placement is the
        // only thing standing between that and an order this platform cannot
        // settle.
        marketOffersOnly("COD");

        assertThatThrownBy(() ->
            eligibility.requireAvailable(storeId, websiteId, websiteMarketId, "UPI"))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("legacy PREPAID is satisfied by any prepaid method the market offers")
    void legacy_prepaid_still_resolves() {
        marketOffersOnly("UPI");

        // Existing carts and orders hold 'PREPAID', which recorded that the
        // customer paid online rather than how. Rewriting them to a specific
        // method would invent a fact nobody captured.
        eligibility.requireAvailable(storeId, websiteId, websiteMarketId, "PREPAID");

        marketOffersOnly("COD");
        assertThatThrownBy(() ->
            eligibility.requireAvailable(storeId, websiteId, websiteMarketId, "PREPAID"))
            .as("a COD-only market has no prepaid method to satisfy it")
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("an override with nothing enabled means the market takes no payment at all")
    void enabling_nothing_offers_nothing() {
        jdbc.update("DELETE FROM website_market_payment_option WHERE website_market_id = ?",
            websiteMarketId);
        jdbc.update("""
            INSERT INTO website_market_payment_option
                   (website_market_id, method, enabled, display_order)
            VALUES (?, 'COD', false, 0)
            """, websiteMarketId);

        // Rows present with none enabled is a deliberate decision, not an
        // absence of one — it must not fall back to the store's capability.
        assertThat(eligibility.availableFor(storeId, websiteId, websiteMarketId)).isEmpty();
    }

    @Test
    @DisplayName("a market override cannot re-enable COD disabled by its store")
    void market_cod_is_bounded_by_store_policy() {
        marketOffersOnly("COD");
        jdbc.update("UPDATE store SET cod_enabled=false WHERE id=?", storeId);

        assertThat(eligibility.availableFor(storeId, websiteId, websiteMarketId)).isEmpty();
        assertThatThrownBy(() -> eligibility.requireAvailable(
            storeId, websiteId, websiteMarketId, "COD"))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("an explicitly offered prepaid method still needs an active store route")
    void explicit_prepaid_method_must_be_routable() {
        marketOffersOnly("UPI");
        jdbc.update("DELETE FROM store_merchant_account WHERE store_id=?", storeId);

        assertThat(eligibility.availableFor(storeId, websiteId, websiteMarketId)).isEmpty();
    }

    @Test
    @DisplayName("payment option administration persists and exposes a pinned route")
    void payment_options_have_an_admin_write_path() {
        configuration.setPaymentOptions(websiteId, websiteMarketId, java.util.List.of(
            new WebsiteMarketConfigurationService.PaymentOptionAssignment(
                "UPI", true, 1, merchantAccount)));

        assertThat(configuration.paymentOptions(websiteId, websiteMarketId))
            .singleElement().satisfies(option -> {
                assertThat(option.method()).isEqualTo("UPI");
                assertThat(option.merchantAccountId()).isEqualTo(merchantAccount);
            });
        assertThat(eligibility.routedAccount(storeId, websiteId, websiteMarketId, "UPI"))
            .contains(merchantAccount);
    }
}
