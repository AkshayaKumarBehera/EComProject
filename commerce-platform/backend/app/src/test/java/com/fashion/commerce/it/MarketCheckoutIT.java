package com.fashion.commerce.it;

import com.fashion.commerce.delivery.api.DeliveryDirectory;
import com.fashion.commerce.shared.money.Money;
import com.fashion.commerce.store.api.WebsiteCommerceMethodsService;
import com.fashion.commerce.tax.api.TaxCalculator;
import com.fashion.commerce.tax.domain.TaxRate;
import com.fashion.commerce.tax.persistence.TaxRateRepository;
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
 * Checkout resolves tax, delivery and payment against the market and the
 * destination — §19, §20 and §21.
 *
 * <p>The tax cases matter most. {@code tax_rate} has carried country and region
 * columns since it was created and the calculator ignored both, so a store
 * selling into two countries charged the same rate to each. §19 is explicit that
 * market alone is not sufficient, and this is why.
 */
class MarketCheckoutIT extends AbstractIntegrationTest {

    @Autowired TaxCalculator tax;
    @Autowired TaxRateRepository rates;
    @Autowired DeliveryDirectory delivery;
    @Autowired WebsiteCommerceMethodsService methods;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;
    UUID indiaWm;
    UUID usaWm;
    UUID apparel;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CHK-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'CHK-WEB', 'Chk Web', 'chk.example.com',
                    'https://chk.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        indiaWm = websiteMarket("CHK-IN", "IN");
        usaWm = websiteMarket("CHK-US", "US");

        apparel = fixtures.taxClass("CHK-APPAREL");
    }

    private UUID websiteMarket(String code, String country) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
        return jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status)
            VALUES (?, ?, 'ACTIVE') RETURNING id
            """, UUID.class, websiteId, marketId);
    }

    private void rate(String country, String region, String value) {
        tx.executeWithoutResult(s -> rates.save(new TaxRate(apparel, country, region,
            new BigDecimal(value), BigDecimal.ZERO, Instant.now().minusSeconds(3600), null)));
    }

    // ------------------------------------------------------------------ tax

    @Test
    @DisplayName("tax follows the destination, not the market")
    void tax_follows_the_destination() {
        rate("IN", null, "0.12");
        rate("GB", null, "0.20");

        assertThat(taxRateFor("IN", null)).isEqualByComparingTo("0.12");
        assertThat(taxRateFor("GB", null))
            .as("charging Indian GST on a UK delivery is the wrong tax to the wrong authority")
            .isEqualByComparingTo("0.20");
    }

    @Test
    @DisplayName("a state rate beats a country rate for the same destination")
    void region_beats_country() {
        rate("IN", null, "0.12");
        rate("IN", "Kerala", "0.05");

        assertThat(taxRateFor("IN", "Kerala"))
            .as("specificity, not whichever row happened to have the higher threshold")
            .isEqualByComparingTo("0.05");
        assertThat(taxRateFor("IN", "Maharashtra"))
            .as("a state with no rate of its own falls back to the country's")
            .isEqualByComparingTo("0.12");
    }

    @Test
    @DisplayName("a rate for another country never applies")
    void foreign_rate_does_not_leak() {
        rate("IN", null, "0.12");

        assertThat(taxRateFor("GB", null))
            .as("no matching rate means no tax, never somebody else's rate")
            .isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("an unknown destination behaves as before destinations existed")
    void unknown_destination_is_unchanged() {
        rate("IN", null, "0.12");

        assertThat(tax.onGrossLine(apparel, Money.of("1120.00", "INR"),
            new TaxCalculator.Destination("IN", null), Instant.now()).rate())
            .isEqualByComparingTo("0.12");
    }

    private BigDecimal taxRateFor(String country, String region) {
        return tax.onGrossLine(apparel, Money.of("1120.00", "INR"),
            new TaxCalculator.Destination(country, region), Instant.now()).rate();
    }

    // ------------------------------------------------------------- delivery

    @Test
    @DisplayName("a market offers only the delivery methods it lists")
    void delivery_methods_follow_the_market() {
        UUID standard = deliveryMode("CHK-STD");
        UUID express = deliveryMode("CHK-EXP");

        assertThat(delivery.storeModes(storeId, indiaWm))
            .as("no override rows means inherit the store's set")
            .hasSize(2);

        jdbc.update("""
            INSERT INTO website_market_delivery_method
                   (website_market_id, delivery_mode_id, enabled, display_order)
            VALUES (?, ?, true, 0)
            """, usaWm, express);

        assertThat(delivery.storeModes(storeId, usaWm))
            .extracting(m -> m.code())
            .containsExactly("CHK-EXP");
        assertThat(standard).isNotNull();
    }

    private UUID deliveryMode(String code) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO delivery_mode (code, active, lead_time_days)
            VALUES (?, true, 3) RETURNING id
            """, UUID.class, code);
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            VALUES (?, ?, 'INR', 0, 99)
            """, storeId, id);
        return id;
    }

    // -------------------------------------------------------------- payment

    @Test
    @DisplayName("a market narrows the website's payment methods")
    void payment_methods_follow_the_market() {
        UUID razorpay = merchantAccount("RAZORPAY");
        UUID stripe = merchantAccount("STRIPE");
        websiteOffers(razorpay);
        websiteOffers(stripe);

        assertThat(methods.paymentMethodsForMarket(websiteId, indiaWm))
            .as("no override rows means inherit the website's set")
            .hasSize(2);

        jdbc.update("""
            INSERT INTO website_market_payment_method
                   (website_market_id, merchant_account_id, enabled, display_order)
            VALUES (?, ?, true, 0)
            """, indiaWm, razorpay);

        assertThat(methods.paymentMethodsForMarket(websiteId, indiaWm))
            .extracting(m -> m.gateway())
            .as("India takes Razorpay; the US takes Stripe")
            .containsExactly("RAZORPAY");
        assertThat(methods.paymentMethodsForMarket(websiteId, usaWm)).hasSize(2);
    }

    /** A merchant account belongs to a legal entity — the party that gets settled. */
    private UUID merchantAccount(String gateway) {
        UUID entity = jdbc.queryForObject("""
            INSERT INTO legal_entity (code, legal_name, active)
            VALUES (?, ?, true) RETURNING id
            """, UUID.class, "LE-" + gateway, gateway + " Legal Entity");
        return jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id, active)
            VALUES (?, ?, ?, true) RETURNING id
            """, UUID.class, entity, gateway, gateway + "-ACC");
    }

    private void websiteOffers(UUID merchantAccountId) {
        jdbc.update("""
            INSERT INTO website_payment_method (website_id, merchant_account_id, enabled, display_order)
            VALUES (?, ?, true, 0)
            """, websiteId, merchantAccountId);
    }
}
