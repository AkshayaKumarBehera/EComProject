package com.fashion.commerce.it;

import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.store.api.CommerceContextResolver;
import com.fashion.commerce.store.api.CommerceContextResolver.RequestSignals;
import com.fashion.commerce.store.api.MarketResolver;
import com.fashion.commerce.store.api.WebsiteResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Host → Website → Market → CommerceContext, and the refusals along the way.
 *
 * <p>The §47 shape: ONE website, three markets, switched without changing the
 * website. Most of these tests are about what must <em>not</em> resolve — the
 * host is attacker-controlled, and a resolver that falls back to a default is
 * indistinguishable from a correct one until someone forges a Host header.
 */
class CommerceContextResolutionIT extends AbstractIntegrationTest {

    @Autowired CommerceContextResolver contexts;
    @Autowired WebsiteResolver websites;
    @Autowired MarketResolver markets;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("GLOBAL-FASHION");
        jdbc.update("INSERT INTO currency (code) VALUES ('USD') ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO currency (code) VALUES ('GBP') ON CONFLICT DO NOTHING");

        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                                 default_currency, default_locale)
            VALUES (?, 'GLOBAL-WEB', 'Global Web', 'www.myfashion.com',
                    'https://www.myfashion.com', 'IN', 'ACTIVE', NULL, NULL) RETURNING id
            """, UUID.class, storeId);

        market("GF-INDIA", "IN", "INR", true);
        market("GF-USA", "US", "USD", false);
        market("GF-UK", "GB", "GBP", false);
    }

    /** One market, live, with its own currency — the whole point being one website. */
    private void market(String code, String country, String currency, boolean isDefault) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,?,true)",
            marketId, country);

        UUID websiteMarketId = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default, default_currency)
            VALUES (?, ?, 'ACTIVE', ?, ?) RETURNING id
            """, UUID.class, websiteId, marketId, isDefault, currency);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, ?, true, true)
            """, websiteMarketId, currency);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, websiteMarketId);
    }

    @Test
    @DisplayName("one website switches INDIA → USA → UK without the website changing")
    void one_website_serves_three_markets() {
        CommerceContext india = resolve(null);
        assertThat(india.marketCode()).isEqualTo("GF-INDIA");
        assertThat(india.currency()).isEqualTo("INR");
        assertThat(india.country()).isEqualTo("IN");

        CommerceContext usa = resolve("GF-USA");
        assertThat(usa.currency()).isEqualTo("USD");
        assertThat(usa.country()).isEqualTo("US");

        CommerceContext uk = resolve("GF-UK");
        assertThat(uk.currency()).isEqualTo("GBP");
        assertThat(uk.country()).isEqualTo("GB");

        assertThat(india.websiteId()).isEqualTo(usa.websiteId()).isEqualTo(uk.websiteId());
        assertThat(india.storeId()).isEqualTo(uk.storeId());
    }

    @Test
    @DisplayName("an unknown host resolves nothing rather than falling back to a default site")
    void unknown_host_is_refused() {
        assertThat(contexts.resolve(RequestSignals.ofHost("evil.example.com")))
            .as("falling back would let a forged Host reach a site the request never routed to")
            .isEmpty();
        assertThat(websites.resolveByHost("evil.example.com")).isEmpty();
    }

    @Test
    @DisplayName("a malformed host is rejected rather than cleaned up")
    void malformed_host_is_refused() {
        assertThat(websites.resolveByHost("www.myfashion.com/../admin")).isEmpty();
        assertThat(websites.resolveByHost("www.myfashion.com evil")).isEmpty();
        assertThat(websites.resolveByHost("")).isEmpty();
        assertThat(websites.resolveByHost(null)).isEmpty();
    }

    @Test
    @DisplayName("the port is stripped and case ignored, so a dev port does not hide the site")
    void host_is_normalised() {
        assertThat(websites.resolveByHost("WWW.MyFashion.com:8443"))
            .map(WebsiteResolver.WebsiteRef::code).contains("GLOBAL-WEB");
    }

    @Test
    @DisplayName("a market from another website cannot be reached by naming it")
    void foreign_market_is_not_reachable() {
        UUID otherStore = fixtures.store("OTHER-STORE");
        UUID otherWebsite = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'OTHER-WEB', 'Other', 'other.example.com', 'https://other.example.com',
                    'IN', 'ACTIVE') RETURNING id
            """, UUID.class, otherStore);
        UUID foreignMarket = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('SECRET-MKT', 'Secret', 'ACTIVE', 'IN', 'NONE', 'secret') RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', true)
            """, otherWebsite, foreignMarket);

        // Asking our website for the other website's market falls back to ours.
        assertThat(resolve("SECRET-MKT").marketCode())
            .as("existing is not enough — the market must belong to this website")
            .isEqualTo("GF-INDIA");
    }

    @Test
    @DisplayName("an archived market is not reachable, and the default takes over")
    void archived_market_is_not_reachable() {
        jdbc.update("UPDATE market SET status = 'ARCHIVED' WHERE code = 'GF-UK'");

        assertThat(resolve("GF-UK").marketCode()).isEqualTo("GF-INDIA");
        assertThat(markets.availableMarkets(websiteId))
            .extracting(MarketResolver.MarketRef::marketCode)
            .containsExactlyInAnyOrder("GF-INDIA", "GF-USA");
    }

    @Test
    @DisplayName("a website that is not active is unreachable even on the right host")
    void inactive_website_is_unreachable() {
        jdbc.update("UPDATE website SET status = 'INACTIVE' WHERE id = ?", websiteId);
        assertThat(contexts.resolve(RequestSignals.ofHost("www.myfashion.com"))).isEmpty();
    }

    @Test
    @DisplayName("the legacy X-Store path still resolves a store and reports no market")
    void legacy_store_code_path_is_preserved() {
        Optional<CommerceContext> context =
            contexts.resolve(RequestSignals.ofStoreCode("GLOBAL-FASHION"));

        assertThat(context).isPresent();
        assertThat(context.get().storeCode()).isEqualTo("GLOBAL-FASHION");
        assertThat(context.get().hasMarket())
            .as("a store code names a store; callers needing a market must check, not assume")
            .isFalse();
    }

    private CommerceContext resolve(String marketSelection) {
        return contexts.resolve(new RequestSignals("www.myfashion.com", null, null,
                marketSelection, null, null, null))
            .orElseThrow(() -> new AssertionError("expected a resolved context"));
    }
}
