package com.fashion.commerce.it;

import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.ConfigurationSource;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.CustomerSelection;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.EffectiveConfiguration;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The inheritance chain, level by level.
 *
 * <p>These tests exist because the chain is the feature: a resolver that
 * returns the right value from the wrong level is indistinguishable from a
 * correct one until somebody changes a store default and nothing moves.
 */
class EffectiveConfigurationIT extends AbstractIntegrationTest {

    @Autowired EffectiveCommerceConfigurationResolver resolver;
    @Autowired WebsiteMarketAdminService websiteMarkets;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;
    UUID marketId;
    UUID websiteMarketId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-EFF");
        // Reference rows first: currency and locale are foreign keys everywhere.
        jdbc.update("INSERT INTO currency (code) VALUES ('USD') ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO currency (code) VALUES ('GBP') ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO locale (code, name) VALUES ('en-US','English (US)') ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO locale (code, name) VALUES ('hi-IN','Hindi') ON CONFLICT DO NOTHING");
        // Store speaks USD/en-US, as §7's worked example does.
        jdbc.update("UPDATE store SET default_currency = 'USD', default_locale = 'en-US' WHERE id = ?",
            storeId);
        jdbc.update("INSERT INTO store_currency (store_id, currency) VALUES (?,'USD') ON CONFLICT DO NOTHING",
            storeId);
        jdbc.update("INSERT INTO store_locale (store_id, locale) VALUES (?,'en-US') ON CONFLICT DO NOTHING",
            storeId);

        // Website inherits: both defaults NULL, which V37 made expressible.
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                                 default_currency, default_locale)
            VALUES (?, 'EFF-WEB', 'Effective Web', 'eff.example.com', 'https://eff.example.com',
                    'IN', 'ACTIVE', NULL, NULL) RETURNING id
            """, UUID.class, storeId);

        marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('EFF-INDIA', 'India', 'ACTIVE', 'IN', 'IN_GST', 'eff-india') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            marketId);

        websiteMarketId = tx.execute(s -> websiteMarkets.assign(websiteId, marketId)).id();
        // The storefront path now refuses anything not live, so the fixture has
        // to be live. Set directly rather than through changeStatus, whose own
        // activation rules are a separate concern from the resolver's.
        jdbc.update("UPDATE website_market SET status = 'ACTIVE' WHERE id = ?", websiteMarketId);
    }

    private void marketSupports(String currency, String locale) {
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, ?, true, false) ON CONFLICT DO NOTHING
            """, websiteMarketId, currency);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, ?, true, false) ON CONFLICT DO NOTHING
            """, websiteMarketId, locale);
    }

    @Test
    @DisplayName("the worked example resolves each property from its own level")
    void worked_example() {
        // WM INDIA: INR default, supporting en-IN and hi-IN.
        marketSupports("INR", "en-IN");
        marketSupports("INR", "hi-IN");
        jdbc.update("UPDATE website_market SET default_currency = 'INR' WHERE id = ?", websiteMarketId);

        EffectiveConfiguration effective = resolver.resolve(websiteMarketId,
            new CustomerSelection(null, "hi-IN", null));

        assertThat(effective.currency().value()).isEqualTo("INR");
        assertThat(effective.currency().source()).isEqualTo(ConfigurationSource.WEBSITE_MARKET);

        assertThat(effective.language().value()).isEqualTo("hi-IN");
        assertThat(effective.language().source())
            .as("the customer asked for a language the market supports")
            .isEqualTo(ConfigurationSource.CUSTOMER_SELECTION);

        assertThat(effective.country().value()).isEqualTo("IN");
        assertThat(effective.guestCheckout().value()).isTrue();
        assertThat(effective.guestCheckout().source())
            .as("""
                WEBSITE, not PLATFORM — and that is a schema limitation, not the \
                resolver's choice. website.guest_checkout_enabled is NOT NULL, so a \
                website can never be absent on it and the platform level is \
                unreachable, exactly as default_currency was before V37. Making the \
                three checkout booleans nullable touches 44 call sites across the \
                admin API, backoffice and storefront, so it is recorded in \
                CONFIGURATION_PRECEDENCE.md rather than done here.""")
            .isEqualTo(ConfigurationSource.WEBSITE);
    }

    @Test
    @DisplayName("with no market override the store's default is inherited through the website")
    void store_default_is_inherited() {
        // The market supports what the store speaks, and overrides nothing.
        marketSupports("USD", "en-US");

        EffectiveConfiguration effective = resolver.resolve(websiteMarketId);

        assertThat(effective.currency().value()).isEqualTo("USD");
        assertThat(effective.currency().source())
            .as("website is NULL, so the chain reaches the store — the level V37 made reachable")
            .isEqualTo(ConfigurationSource.STORE);
        assertThat(effective.language().source()).isEqualTo(ConfigurationSource.STORE);
    }

    @Test
    @DisplayName("an inherited value the market does not support is skipped, not adopted")
    void unsupported_inherited_value_is_skipped() {
        // Store speaks USD; this market trades only in GBP.
        marketSupports("GBP", "en-US");

        EffectiveConfiguration effective = resolver.resolve(websiteMarketId);

        assertThat(effective.currency().value())
            .as("adopting USD would produce a context this market cannot transact in")
            .isEqualTo("GBP");
        assertThat(effective.supportedCurrencies()).containsExactly("GBP");
    }

    @Test
    @DisplayName("an unsupported customer preference falls back rather than failing")
    void stale_customer_preference_falls_back() {
        marketSupports("INR", "en-IN");
        jdbc.update("UPDATE website_market SET default_currency = 'INR' WHERE id = ?", websiteMarketId);

        // The customer's saved language was dropped by this market since.
        EffectiveConfiguration effective = resolver.resolve(websiteMarketId,
            new CustomerSelection(null, "hi-IN", null));

        assertThat(effective.language().value()).isEqualTo("en-IN");
        assertThat(effective.language().source())
            .as("a stale preference is a customer whose configuration moved, not an attack")
            .isNotEqualTo(ConfigurationSource.CUSTOMER_SELECTION);
    }

    @Test
    @DisplayName("a market spanning several countries lets the customer pick one of them")
    void multi_country_market() {
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'CA',false)",
            marketId);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'US',false)",
            marketId);
        marketSupports("USD", "en-US");

        assertThat(resolver.resolve(websiteMarketId).country().value())
            .as("the market's default country wins when the customer has no preference")
            .isEqualTo("IN");

        EffectiveConfiguration chosen = resolver.resolve(websiteMarketId,
            new CustomerSelection(null, null, "CA"));
        assertThat(chosen.country().value()).isEqualTo("CA");
        assertThat(chosen.country().source()).isEqualTo(ConfigurationSource.CUSTOMER_SELECTION);

        assertThat(chosen.supportedCountries()).containsExactlyInAnyOrder("IN", "CA", "US");
    }

    @Test
    @DisplayName("a country outside the market is refused even though it is a real country")
    void country_outside_the_market_is_refused() {
        marketSupports("USD", "en-US");

        EffectiveConfiguration effective = resolver.resolve(websiteMarketId,
            new CustomerSelection(null, null, "GB"));

        assertThat(effective.country().value())
            .as("GB exists, but this market does not cover it")
            .isEqualTo("IN");
        assertThat(effective.country().source()).isNotEqualTo(ConfigurationSource.CUSTOMER_SELECTION);
    }

    @Test
    @DisplayName("a shopper cannot reach a market that is not live")
    void inactive_chain_is_refused() {
        marketSupports("USD", "en-US");

        jdbc.update("UPDATE website_market SET status = 'DRAFT' WHERE id = ?", websiteMarketId);
        assertThatThrownBy(() -> resolver.resolve(websiteMarketId))
            .hasMessageContaining("not active");

        jdbc.update("UPDATE website_market SET status = 'ACTIVE' WHERE id = ?", websiteMarketId);
        jdbc.update("UPDATE market SET status = 'INACTIVE' WHERE id = ?", marketId);
        assertThatThrownBy(() -> resolver.resolve(websiteMarketId))
            .hasMessageContaining("not active");

        jdbc.update("UPDATE market SET status = 'ACTIVE' WHERE id = ?", marketId);
        jdbc.update("UPDATE website SET status = 'INACTIVE' WHERE id = ?", websiteId);
        assertThatThrownBy(() -> resolver.resolve(websiteMarketId))
            .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("the back office can still resolve a draft market, or activation could never happen")
    void configuration_view_ignores_the_lifecycle_gate() {
        marketSupports("USD", "en-US");
        jdbc.update("UPDATE website_market SET status = 'DRAFT' WHERE id = ?", websiteMarketId);

        EffectiveConfiguration effective = resolver.resolveForConfiguration(websiteMarketId);

        assertThat(effective.currency().value())
            .as("readiness has to see what a draft market would resolve to before activating it")
            .isEqualTo("USD");
    }

    @Test
    @DisplayName("a customer preference in the wrong case is honoured, not silently dropped")
    void preference_matching_is_case_insensitive() {
        marketSupports("INR", "en-IN");
        jdbc.update("UPDATE website_market SET default_currency = 'INR' WHERE id = ?", websiteMarketId);

        EffectiveConfiguration effective = resolver.resolve(websiteMarketId,
            new CustomerSelection("inr", "EN-in", null));

        assertThat(effective.currency().value())
            .as("the stored spelling is returned, so everything downstream compares equal")
            .isEqualTo("INR");
        assertThat(effective.language().value()).isEqualTo("en-IN");
        assertThat(effective.language().source()).isEqualTo(ConfigurationSource.CUSTOMER_SELECTION);
    }

    @Test
    @DisplayName("the last-resort value reports the level its set actually came from")
    void fallback_reports_the_real_source() {
        // Store supports USD; nothing in the chain names a currency this market
        // can honour, so the answer comes from the store's set — and must say so.
        jdbc.update("UPDATE website_market SET default_currency = NULL WHERE id = ?", websiteMarketId);
        jdbc.update("UPDATE store SET default_currency = 'GBP' WHERE id = ?", storeId);

        EffectiveConfiguration effective = resolver.resolve(websiteMarketId);

        assertThat(effective.currency().value()).isEqualTo("USD");
        assertThat(effective.currency().source())
            .as("reporting WEBSITE_MARKET here would be a lie, and §34 exists to prevent exactly that")
            .isEqualTo(ConfigurationSource.STORE);
    }
}
