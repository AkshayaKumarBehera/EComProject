package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.ConfigurationSource;
import com.fashion.commerce.store.api.MarketResolver.MarketRef;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every database read the configuration chain needs, in one cacheable place.
 *
 * <h2>Why this is a separate bean</h2>
 *
 * Two reasons, and the second is the important one.
 *
 * <p>Spring's cache proxy only intercepts calls that arrive from outside the
 * bean, so a {@code @Cacheable} method the resolver called on itself would
 * silently never cache. Separating the loader makes the caching real rather
 * than decorative.
 *
 * <p>More importantly, it draws the line between what is cacheable and what is
 * not. Everything here is keyed by a WebsiteMarket id alone — no shopper's
 * currency, language or country appears in a key. The customer's selection is
 * applied by the resolver, in memory, over what this returns. That separation is
 * what makes the cache safe to key on: a per-selection cache would be keyed on
 * client input, and an attacker could churn it with currencies nobody offers.
 */
@Component
class CommerceConfigurationSnapshots {

    private final JdbcTemplate jdbc;

    CommerceConfigurationSnapshots(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** One row of the whole chain, so the walk above it is pure logic with no further queries. */
    record Chain(
        UUID storeId, UUID websiteId, UUID websiteMarketId, UUID marketId, String marketCode,
        String wmCurrency, String wmLanguage,
        String websiteCurrency, String websiteLanguage,
        String storeCurrency, String storeLanguage,
        String marketDefaultCountry,
        Boolean websiteGuestCheckout, Boolean websiteRegistration, Boolean websiteCheckout,
        Integer storeReturnWindow,
        String websiteStatus, String marketStatus, String websiteMarketStatus) {}

    /**
     * A supported set and the level that supplied it.
     *
     * <p>The source travels with the values because the last-resort branch of the
     * walk answers from this set — and reporting that answer as WEBSITE_MARKET
     * when the set was inherited from the store is exactly the kind of lie §34
     * exists to prevent.
     */
    record SupportedSet(List<String> values, ConfigurationSource source) {}

    /**
     * Everything one WebsiteMarket's configuration resolves from, before any
     * customer selection is applied.
     */
    record Snapshot(Chain chain, SupportedSet currencies, SupportedSet languages,
                    List<String> countries, String wmDefaultCurrency, String wmDefaultLanguage) {}

    /**
     * Loads the whole snapshot in one go, and caches it.
     *
     * <p>The two "default row" lookups are read eagerly, where the uncached code
     * fetched them lazily behind a supplier. That trades two queries on a cache
     * miss for zero on every hit, which is the right way round for a read that
     * happens on every request.
     *
     * @throws BusinessException 404 when no such WebsiteMarket exists. Not
     *         cached — a miss for an id that does not exist must not be stored.
     */
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CommerceConfigurationCaches.CONFIGURATION, sync = true)
    public Snapshot load(UUID websiteMarketId) {
        Chain chain = chain(websiteMarketId);
        return new Snapshot(chain,
            supportedCurrencies(chain), supportedLanguages(chain), supportedCountries(chain.marketId()),
            wmDefaultCurrency(websiteMarketId), wmDefaultLanguage(websiteMarketId));
    }

    /**
     * Every live market of a website, in precedence order.
     *
     * <p>Lives here rather than on {@code DefaultMarketResolver} because that
     * resolver answers a market lookup from this list — and a {@code @Cacheable}
     * method a bean calls on itself is never intercepted, so the cache would
     * have been decoration. Crossing a bean boundary is what makes it real.
     *
     * <p>Every level must be live, not just the market row. An active
     * WebsiteMarket pointing at an archived Market is a configuration that
     * outlived its subject; serving it would expose a market somebody retired.
     */
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CommerceConfigurationCaches.MARKETS, sync = true)
    public List<MarketRef> liveMarkets(UUID websiteId) {
        return jdbc.query("""
            SELECT wm.id AS website_market_id, m.id AS market_id, m.code, m.name,
                   m.url_prefix, wm.is_default,
                   COALESCE(array_agg(mc.country_code ORDER BY mc.is_default DESC, mc.country_code)
                       FILTER (WHERE mc.country_code IS NOT NULL), ARRAY[]::varchar[]) AS countries
              FROM website_market wm
              JOIN market  m ON m.id = wm.market_id
              JOIN website w ON w.id = wm.website_id
              LEFT JOIN market_country mc ON mc.market_id = m.id
             WHERE wm.website_id = ?
               AND wm.status = 'ACTIVE' AND m.status = 'ACTIVE' AND w.status = 'ACTIVE'
             GROUP BY wm.id, m.id, m.code, m.name, m.url_prefix, wm.is_default
             ORDER BY wm.is_default DESC, m.code
            """,
            (rs, n) -> new MarketRef(rs.getObject("website_market_id", UUID.class),
                rs.getObject("market_id", UUID.class), rs.getString("code"), rs.getString("name"),
                rs.getString("url_prefix"),
                java.util.Arrays.asList((String[]) rs.getArray("countries").getArray()),
                rs.getBoolean("is_default")),
            websiteId);
    }

    // ------------------------------------------------------------- supported

    /**
     * The market's supported set, or the first parent level that has one.
     *
     * <p>No rows means inherit; rows present mean this level decides, even if
     * every one of them is disabled — that is a market deliberately offering
     * nothing, not a market with no opinion.
     */
    private SupportedSet supportedCurrencies(Chain chain) {
        if (hasRows("website_market_currency", "website_market_id", chain.websiteMarketId())) {
            return new SupportedSet(jdbc.queryForList("""
                SELECT currency FROM website_market_currency
                 WHERE website_market_id = ? AND enabled ORDER BY currency
                """, String.class, chain.websiteMarketId()), ConfigurationSource.WEBSITE_MARKET);
        }
        List<String> website = jdbc.queryForList("""
            SELECT currency FROM website_currency WHERE website_id = ? AND enabled ORDER BY currency
            """, String.class, chain.websiteId());
        if (!website.isEmpty()) return new SupportedSet(website, ConfigurationSource.WEBSITE);

        return new SupportedSet(jdbc.queryForList(
            "SELECT currency FROM store_currency WHERE store_id = ? ORDER BY currency",
            String.class, chain.storeId()), ConfigurationSource.STORE);
    }

    private SupportedSet supportedLanguages(Chain chain) {
        if (hasRows("website_market_language", "website_market_id", chain.websiteMarketId())) {
            return new SupportedSet(jdbc.queryForList("""
                SELECT locale FROM website_market_language
                 WHERE website_market_id = ? AND enabled ORDER BY locale
                """, String.class, chain.websiteMarketId()), ConfigurationSource.WEBSITE_MARKET);
        }
        List<String> website = jdbc.queryForList("""
            SELECT locale FROM website_language WHERE website_id = ? AND enabled ORDER BY locale
            """, String.class, chain.websiteId());
        if (!website.isEmpty()) return new SupportedSet(website, ConfigurationSource.WEBSITE);

        return new SupportedSet(jdbc.queryForList(
            "SELECT locale FROM store_locale WHERE store_id = ? ORDER BY locale",
            String.class, chain.storeId()), ConfigurationSource.STORE);
    }

    private List<String> supportedCountries(UUID marketId) {
        return jdbc.queryForList("""
            SELECT country_code FROM market_country WHERE market_id = ?
             ORDER BY is_default DESC, country_code
            """, String.class, marketId);
    }

    private boolean hasRows(String table, String column, UUID id) {
        Long n = jdbc.queryForObject(
            "SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Long.class, id);
        return n != null && n > 0;
    }

    private String wmDefaultCurrency(UUID websiteMarketId) {
        return one("""
            SELECT currency FROM website_market_currency
             WHERE website_market_id = ? AND is_default AND enabled
            """, websiteMarketId);
    }

    private String wmDefaultLanguage(UUID websiteMarketId) {
        return one("""
            SELECT locale FROM website_market_language
             WHERE website_market_id = ? AND is_default AND enabled
            """, websiteMarketId);
    }

    private String one(String sql, UUID id) {
        return jdbc.query(sql, (rs, n) -> rs.getString(1), id).stream().findFirst().orElse(null);
    }

    private Chain chain(UUID websiteMarketId) {
        Optional<Chain> chain = jdbc.query("""
            SELECT s.id  AS store_id, w.id AS website_id, wm.id AS website_market_id,
                   m.id  AS market_id, m.code AS market_code,
                   wm.default_currency AS wm_currency, wm.default_locale AS wm_language,
                   w.default_currency  AS website_currency, w.default_locale AS website_language,
                   s.default_currency  AS store_currency,  s.default_locale  AS store_language,
                   m.country AS market_default_country,
                   w.guest_checkout_enabled, w.customer_registration_enabled, w.checkout_enabled,
                   s.return_window_days,
                   w.status AS website_status, m.status AS market_status, wm.status AS wm_status
              FROM website_market wm
              JOIN website w ON w.id = wm.website_id
              JOIN store   s ON s.id = w.store_id
              JOIN market  m ON m.id = wm.market_id
             WHERE wm.id = ?
            """, (rs, n) -> new Chain(
                rs.getObject("store_id", UUID.class), rs.getObject("website_id", UUID.class),
                rs.getObject("website_market_id", UUID.class), rs.getObject("market_id", UUID.class),
                rs.getString("market_code"),
                rs.getString("wm_currency"), rs.getString("wm_language"),
                rs.getString("website_currency"), rs.getString("website_language"),
                rs.getString("store_currency"), rs.getString("store_language"),
                rs.getString("market_default_country"),
                (Boolean) rs.getObject("guest_checkout_enabled"),
                (Boolean) rs.getObject("customer_registration_enabled"),
                (Boolean) rs.getObject("checkout_enabled"),
                (Integer) rs.getObject("return_window_days"),
                rs.getString("website_status"), rs.getString("market_status"),
                rs.getString("wm_status")),
            websiteMarketId).stream().findFirst();

        return chain.orElseThrow(
            () -> BusinessException.notFound("WebsiteMarket", websiteMarketId.toString()));
    }
}
