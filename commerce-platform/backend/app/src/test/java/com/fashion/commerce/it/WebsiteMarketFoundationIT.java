package com.fashion.commerce.it;

import com.fashion.commerce.store.api.MarketAdminService;
import com.fashion.commerce.store.api.MarketAdminService.MarketCommand;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WebsiteMarketFoundationIT extends AbstractIntegrationTest {

    @Autowired MarketAdminService markets;
    @Autowired WebsiteMarketAdminService websiteMarkets;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void referenceData() {
        jdbc.update("INSERT INTO currency (code) VALUES ('USD'), ('GBP') ON CONFLICT DO NOTHING");
        jdbc.update("""
            INSERT INTO locale (code, name) VALUES
                ('en-US', 'English (United States)'), ('en-GB', 'English (United Kingdom)')
            ON CONFLICT DO NOTHING
            """);
    }

    @Test
    void the_same_website_can_have_india_usa_and_uk_markets() {
        UUID storeId = fixtures.store("GLOBAL-FASHION-STORE");
        UUID websiteId = website(storeId, "GLOBAL-WEB", "www.myfashion.test");

        var india = activeMarket("INDIA", "India", "IN", "INR", "en-IN");
        var usa = activeMarket("USA", "United States", "US", "USD", "en-US");
        var uk = activeMarket("UK", "United Kingdom", "GB", "GBP", "en-GB");

        var indiaAssignment = websiteMarkets.assign(websiteId, india.id());
        var usaAssignment = websiteMarkets.assign(websiteId, usa.id());
        var ukAssignment = websiteMarkets.assign(websiteId, uk.id());

        // Activation is gated on readiness now, so each market has to be able to
        // trade before it can go live. This test is about one website holding
        // three markets, not about the gate — so it configures what the gate
        // requires rather than working around it.
        tradeable(storeId, websiteId, indiaAssignment.id(), "INR");
        tradeable(storeId, websiteId, usaAssignment.id(), "USD");
        tradeable(storeId, websiteId, ukAssignment.id(), "GBP");

        indiaAssignment = websiteMarkets.changeStatus(websiteId, indiaAssignment.id(),
            WebsiteMarketStatus.ACTIVE);
        usaAssignment = websiteMarkets.changeStatus(websiteId, usaAssignment.id(),
            WebsiteMarketStatus.ACTIVE);
        ukAssignment = websiteMarkets.changeStatus(websiteId, ukAssignment.id(),
            WebsiteMarketStatus.ACTIVE);
        indiaAssignment = websiteMarkets.setDefault(websiteId, indiaAssignment.id());

        assertThat(websiteMarkets.list(websiteId))
            .extracting(WebsiteMarketAdminService.WebsiteMarketView::marketCode)
            .containsExactlyInAnyOrder("INDIA", "USA", "UK");
        assertThat(indiaAssignment.isDefault()).isTrue();
        assertThat(usaAssignment.websiteId()).isEqualTo(websiteId);
        assertThat(ukAssignment.websiteId()).isEqualTo(websiteId);
    }

    @Test
    void one_market_can_contain_multiple_countries() {
        var northAmerica = markets.create("NORTH-AMERICA",
            new MarketCommand("North America", "US", "USD", "en-US", "America/New_York", 0));
        northAmerica = markets.addCountry(northAmerica.id(), "US", true);
        northAmerica = markets.addCountry(northAmerica.id(), "CA", false);
        northAmerica = markets.changeStatus(northAmerica.id(), MarketStatus.ACTIVE);

        assertThat(northAmerica.countries())
            .extracting(MarketAdminService.CountryView::countryCode)
            .containsExactly("CA", "US");
        assertThat(northAmerica.defaultCountry()).isEqualTo("US");
    }

    /** The blockers a market must clear before it may be activated. */
    private void tradeable(UUID storeId, UUID websiteId, UUID websiteMarketId, String currency) {
        jdbc.update("INSERT INTO currency (code) VALUES (?) ON CONFLICT DO NOTHING", currency);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, ?, true, true) ON CONFLICT DO NOTHING
            """, websiteMarketId, currency);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true) ON CONFLICT DO NOTHING
            """, websiteMarketId);

        // Reused across the three markets in this test, so it is created once
        // rather than by fixtures.warehouse(), which always inserts.
        UUID warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name) VALUES ('FOUND-WH', 'Foundation DC')
             ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?) "
            + "ON CONFLICT DO NOTHING", storeId, warehouse);

        UUID legalEntity = jdbc.queryForObject("""
            INSERT INTO legal_entity (code, legal_name) VALUES ('FOUND-LE', 'Found Ltd')
             ON CONFLICT (code) DO UPDATE SET legal_name = EXCLUDED.legal_name RETURNING id
            """, UUID.class);
        UUID account = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id, active)
            VALUES (?, 'stub', 'acct_found', true)
             ON CONFLICT (gateway, merchant_id) DO UPDATE SET active = true RETURNING id
            """, UUID.class, legalEntity);
        jdbc.update("""
            INSERT INTO website_payment_method (website_id, merchant_account_id, enabled, display_order)
            VALUES (?, ?, true, 1) ON CONFLICT DO NOTHING
            """, websiteId, account);
        jdbc.update("""
            INSERT INTO store_merchant_account(store_id, merchant_account_id, priority, active)
            VALUES (?, ?, 0, true) ON CONFLICT (store_id, merchant_account_id) DO NOTHING
            """, storeId, account);

        UUID mode = jdbc.queryForObject("""
            INSERT INTO delivery_mode (code, lead_time_days, active) VALUES ('found-std', 3, true)
             ON CONFLICT (code) DO UPDATE SET active = true RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO website_delivery_method (website_id, delivery_mode_id, enabled, display_order)
            VALUES (?, ?, true, 1) ON CONFLICT DO NOTHING
            """, websiteId, mode);

        // The markets here run the default IN_GST regime, and readiness treats a
        // regime with no rate as a blocker — charging nothing under a regime that
        // says otherwise is under-collecting tax, not a configuration detail.
        UUID taxClass = jdbc.queryForObject("""
            INSERT INTO tax_class (code, name) VALUES ('FOUND-TAX', 'Foundation')
             ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class);
        for (String taxCountry : new String[] { "IN", "US", "GB" }) {
            jdbc.update("""
                INSERT INTO tax_rate (tax_class_id, country, rate, valid_from)
                SELECT ?, ?, 0.0500, now()
                 WHERE NOT EXISTS (SELECT 1 FROM tax_rate WHERE tax_class_id = ? AND country = ?)
                """, taxClass, taxCountry, taxClass, taxCountry);
        }

        UUID product = jdbc.queryForObject("""
            INSERT INTO product (code) VALUES ('FOUND-PROD')
             ON CONFLICT (code) DO UPDATE SET code = EXCLUDED.code RETURNING id
            """, UUID.class);
        jdbc.update("UPDATE product SET status = 'ACTIVE' WHERE id = ?", product);
        UUID variant = jdbc.queryForObject("""
            INSERT INTO product_variant (product_id, sku) VALUES (?, 'FOUND-PROD-M')
             ON CONFLICT (sku) DO UPDATE SET sku = EXCLUDED.sku RETURNING id
            """, UUID.class, product);
        jdbc.update("INSERT INTO product_store (product_id, store_id) VALUES (?,?) "
            + "ON CONFLICT DO NOTHING", product, storeId);
        jdbc.update("INSERT INTO price_row (variant_id, currency, amount) VALUES (?,?,?) "
            + "ON CONFLICT DO NOTHING", variant, currency, new java.math.BigDecimal("999"));
    }

    private MarketAdminService.MarketView activeMarket(String code, String name, String country,
                                                       String currency, String language) {
        var market = markets.create(code,
            new MarketCommand(name, country, currency, language, null, 0));
        market = markets.addCountry(market.id(), country, true);
        return markets.changeStatus(market.id(), MarketStatus.ACTIVE);
    }

    private UUID website(UUID storeId, String code, String domain) {
        return jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url,
                                 default_locale, default_currency, country)
            VALUES (?, ?, ?, ?, ?, 'en-IN', 'INR', 'IN') RETURNING id
            """, UUID.class, storeId, code, code, domain, "https://" + domain);
    }
}
