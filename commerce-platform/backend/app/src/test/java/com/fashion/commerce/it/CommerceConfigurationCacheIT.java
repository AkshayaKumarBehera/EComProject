package com.fashion.commerce.it;

import com.fashion.commerce.store.api.CommerceContextResolver;
import com.fashion.commerce.store.api.CommerceContextResolver.RequestSignals;
import com.fashion.commerce.store.api.MarketAdminService;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * §38's cache: that it actually caches, and — the half that matters — that an
 * operator's change is not still being served afterwards.
 *
 * <p>A cache nobody can prove is invalidated is worse than no cache. The failure
 * is invisible in development, where everything is evicted by a restart, and
 * shows up in production as a market that keeps selling after it was turned off.
 */
class CommerceConfigurationCacheIT extends AbstractIntegrationTest {

    @Autowired CommerceContextResolver contexts;
    @Autowired MarketAdminService markets;
    @Autowired WebsiteMarketAdminService websiteMarkets;
    @Autowired CacheManager caches;
    @Autowired JdbcTemplate jdbc;

    static final String HOST = "cache-it.example.com";

    UUID storeId;
    UUID websiteId;
    UUID marketId;
    UUID websiteMarketId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CACHE-IT-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                                 default_currency, default_locale)
            VALUES (?, 'CACHE-IT-WEB', 'Cache Web', ?, 'https://' || ?, 'IN', 'ACTIVE', NULL, NULL)
            RETURNING id
            """, UUID.class, storeId, HOST, HOST);

        marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('CACHE-IT-MKT', 'Cache Market', 'ACTIVE', 'IN', 'NONE', 'cache-it') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            marketId);
        websiteMarketId = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default, default_currency)
            VALUES (?, ?, 'ACTIVE', true, 'INR') RETURNING id
            """, UUID.class, websiteId, marketId);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, 'INR', true, true)
            """, websiteMarketId);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, websiteMarketId);

        clearCaches();
    }

    private void clearCaches() {
        for (String name : caches.getCacheNames()) {
            var cache = caches.getCache(name);
            if (cache != null) cache.clear();
        }
    }

    @Test
    @DisplayName("resolving twice populates the caches rather than re-reading the chain")
    void resolution_is_cached() {
        contexts.resolve(RequestSignals.ofHost(HOST));

        assertThat(caches.getCache("commerce.websites").get("host:" + HOST))
            .as("the host lookup is the first query of every request")
            .isNotNull();
        assertThat(caches.getCache("commerce.markets").get(websiteId)).isNotNull();
        assertThat(caches.getCache("commerce.configuration").get(websiteMarketId)).isNotNull();
    }

    @Test
    @DisplayName("a forged host is never cached, so it cannot evict the real ones")
    void unknown_hosts_are_not_cached() {
        contexts.resolve(RequestSignals.ofHost("forged-" + UUID.randomUUID() + ".example.com"));

        // An attacker sending a stream of unknown hosts would otherwise fill a
        // bounded cache with misses and push out the websites that are real.
        assertThat(caches.getCache("commerce.websites").getNativeCache())
            .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(
                com.github.benmanes.caffeine.cache.Cache.class))
            .satisfies(cache -> assertThat(cache.estimatedSize()).isZero());
    }

    @Test
    @DisplayName("deactivating a market stops it resolving on the very next request")
    void deactivation_is_not_served_from_cache() {
        assertThat(contexts.resolve(RequestSignals.ofHost(HOST)))
            .as("warm the cache first, or this test proves nothing")
            .isPresent();

        websiteMarkets.changeStatus(websiteId, websiteMarketId, WebsiteMarketStatus.INACTIVE);

        // The website is still live, but its only market is not — so there is
        // nothing to resolve. Served from cache, this would keep taking orders in
        // a market an operator has already switched off.
        assertThat(contexts.resolve(RequestSignals.ofHost(HOST))).isEmpty();
    }

    @Test
    @DisplayName("a market rename reaches the storefront without waiting for the TTL")
    void configuration_changes_are_evicted() {
        contexts.resolve(RequestSignals.ofHost(HOST));

        markets.update(marketId, new MarketAdminService.MarketCommand(
            "Renamed Market", "IN", "INR", "en-IN", "Asia/Kolkata",
            markets.find(marketId).orElseThrow().rowVersion()));

        assertThat(markets.find(marketId).orElseThrow().name()).isEqualTo("Renamed Market");
        // Whatever the storefront reads next must be the renamed market: the
        // caches are dropped by the write, not by a timer.
        assertThat(caches.getCache("commerce.markets").get(websiteId))
            .as("the write cleared the market cache")
            .isNull();
    }

    @Test
    @DisplayName("archiving a market stops it being offered as a choice")
    void archived_markets_leave_the_switcher() {
        contexts.resolve(RequestSignals.ofHost(HOST));

        websiteMarkets.changeStatus(websiteId, websiteMarketId, WebsiteMarketStatus.INACTIVE);
        markets.changeStatus(marketId, MarketStatus.INACTIVE);

        assertThat(contexts.resolve(RequestSignals.ofHost(HOST))).isEmpty();
    }
}
