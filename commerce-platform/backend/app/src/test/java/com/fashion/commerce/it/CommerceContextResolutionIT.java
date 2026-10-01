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

import com.fashion.commerce.shared.error.BusinessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        // Raw SQL evicts nothing — only the store module's own services do. The
        // TTL would eventually cover this in production; a test must not wait for
        // it, and saying so here is more honest than a status change that looks
        // like it propagated on its own.
        evictCaches();

        assertThat(contexts.resolve(RequestSignals.ofHost("www.myfashion.com"))).isEmpty();
    }

    @Test
    @DisplayName("the host decides the website, even when X-Store names the same store")
    void host_is_authoritative() {
        CommerceContext context = contexts.resolve(new RequestSignals(
                "www.myfashion.com", null, "GLOBAL-FASHION", null, null, null, null, null))
            .orElseThrow();

        // X-Store used to win outright, which meant a store owning several
        // websites resolved no website at all. The host is the better evidence:
        // it is what the customer and the search engine actually saw.
        assertThat(context.websiteId()).isEqualTo(websiteId);
        assertThat(context.marketCode()).isEqualTo("GF-INDIA");
    }

    @Test
    @DisplayName("a host and an X-Store naming different stores is refused, not reinterpreted")
    void a_contradictory_store_header_is_refused() {
        fixtures.store("SOMEONE-ELSE");
        evictCaches();

        // Both values came from the caller and there is no way to tell which is
        // the mistake, so picking either would be guessing — and guessing here
        // means serving one brand's catalogue under another brand's domain.
        assertThatThrownBy(() -> contexts.resolve(new RequestSignals(
                "www.myfashion.com", null, "SOMEONE-ELSE", null, null, null, null, null)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("does not own this site");
    }

    @Test
    @DisplayName("one store with several websites keeps its markets, chosen by host")
    void several_websites_resolve_by_host() {
        UUID second = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                                 default_currency, default_locale)
            VALUES (?, 'GLOBAL-WEB-B', 'Outlet', 'outlet.myfashion.com',
                    'https://outlet.myfashion.com', 'IN', 'ACTIVE', NULL, NULL) RETURNING id
            """, UUID.class, storeId);
        UUID outletMarket = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('GF-OUTLET', 'Outlet', 'ACTIVE', 'IN', 'NONE', 'gf-outlet') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            outletMarket);
        UUID outletAssignment = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default, default_currency)
            VALUES (?, ?, 'ACTIVE', true, 'INR') RETURNING id
            """, UUID.class, second, outletMarket);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, 'INR', true, true)
            """, outletAssignment);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, outletAssignment);
        evictCaches();

        // Before host-first precedence this store resolved no website at all —
        // resolveByStore refuses to choose between two — so both sites lost their
        // markets. The domain now picks, and each keeps its own.
        assertThat(contexts.resolve(RequestSignals.ofHost("www.myfashion.com")).orElseThrow()
            .marketCode()).isEqualTo("GF-INDIA");
        assertThat(contexts.resolve(RequestSignals.ofHost("outlet.myfashion.com")).orElseThrow()
            .marketCode()).isEqualTo("GF-OUTLET");
    }

    @Test
    @DisplayName("X-Store resolves the store's own market, so those clients are not market-blind")
    void store_code_path_reaches_the_market() {
        Optional<CommerceContext> context =
            contexts.resolve(RequestSignals.ofStoreCode("GLOBAL-FASHION"));

        assertThat(context).isPresent();
        assertThat(context.get().storeCode()).isEqualTo("GLOBAL-FASHION");
        // The header still names a store and nothing else picks a website. It is
        // the store's single live website that continues the chain — without
        // that, every X-Store client would be locked out of markets entirely,
        // and the storefront sends this header on every call.
        assertThat(context.get().hasMarket()).isTrue();
        assertThat(context.get().marketCode()).isEqualTo("GF-INDIA");
    }

    @Test
    @DisplayName("a store with no website still resolves, with no market")
    void store_code_path_without_a_website_is_store_only() {
        fixtures.store("NO-WEBSITE-STORE");

        Optional<CommerceContext> context =
            contexts.resolve(RequestSignals.ofStoreCode("NO-WEBSITE-STORE"));

        assertThat(context).isPresent();
        // The pre-market behaviour verbatim: a deployment that has not configured
        // websites must keep working exactly as it did.
        assertThat(context.get().hasMarket()).isFalse();
    }

    @Test
    @DisplayName("a store with two websites resolves no market rather than picking one")
    void two_websites_is_ambiguous_not_arbitrary() {
        jdbc.update("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'GLOBAL-WEB-2', 'Second', 'second.myfashion.com',
                    'https://second.myfashion.com', 'IN', 'ACTIVE')
            """, storeId);
        evictCaches();   // inserted with raw SQL, so nothing evicted it

        Optional<CommerceContext> context =
            contexts.resolve(RequestSignals.ofStoreCode("GLOBAL-FASHION"));

        assertThat(context).isPresent();
        assertThat(context.get().hasMarket())
            .as("two websites are two storefronts; picking one by row order would "
                + "quietly serve the wrong assortment and the wrong prices")
            .isFalse();
    }

    private CommerceContext resolve(String marketSelection) {
        return contexts.resolve(new RequestSignals("www.myfashion.com", null, null,
                marketSelection, null, null, null, null))
            .orElseThrow(() -> new AssertionError("expected a resolved context"));
    }
}
