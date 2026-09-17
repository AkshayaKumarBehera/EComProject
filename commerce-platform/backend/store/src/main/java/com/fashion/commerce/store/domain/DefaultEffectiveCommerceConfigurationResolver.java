package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.PlatformCommerceDefaults;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Walks Platform → Store → Website → WebsiteMarket → customer selection once per
 * property, and reports which level answered.
 *
 * <p>JDBC rather than JPA because this is a read that joins four levels and two
 * support sets in one request; loading four aggregates to pick six scalars off
 * them would be slower and would say less about what is actually being read.
 */
@Service
@EnableConfigurationProperties(PlatformCommerceDefaults.class)
class DefaultEffectiveCommerceConfigurationResolver implements EffectiveCommerceConfigurationResolver {

    private final JdbcTemplate jdbc;
    private final PlatformCommerceDefaults platform;

    DefaultEffectiveCommerceConfigurationResolver(JdbcTemplate jdbc, PlatformCommerceDefaults platform) {
        this.jdbc = jdbc;
        this.platform = platform;
    }

    /** One row of the whole chain, so the walk below is pure logic with no further queries. */
    private record Chain(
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
    private record SupportedSet(List<String> values, ConfigurationSource source) {}

    @Override
    @Transactional(readOnly = true)
    public EffectiveConfiguration resolve(UUID websiteMarketId, CustomerSelection selection) {
        Chain chain = load(websiteMarketId);
        requireLive(chain);
        return build(chain, selection);
    }

    @Override
    @Transactional(readOnly = true)
    public EffectiveConfiguration resolveForConfiguration(UUID websiteMarketId) {
        // No requireLive: readiness must inspect a market before activating it.
        return build(load(websiteMarketId), CustomerSelection.NONE);
    }

    /**
     * Every level of the chain must be live before a shopper may reach it.
     *
     * <p>409 rather than 404: the market exists and the caller may well be
     * allowed to configure it — it is simply not open for business, which is a
     * state conflict, not a missing thing.
     */
    private void requireLive(Chain chain) {
        if (!"ACTIVE".equals(chain.websiteStatus())) {
            throw BusinessException.conflict("website.not_active",
                "This Website is not active");
        }
        if (!"ACTIVE".equals(chain.marketStatus())) {
            throw BusinessException.conflict("market.not_active",
                "This Market is not active");
        }
        if (!"ACTIVE".equals(chain.websiteMarketStatus())) {
            throw BusinessException.conflict("website_market.not_active",
                "This Market is not active on this Website");
        }
    }

    private EffectiveConfiguration build(Chain chain, CustomerSelection selection) {
        CustomerSelection choice = selection == null ? CustomerSelection.NONE : selection;

        SupportedSet currencies = supportedCurrencies(chain);
        SupportedSet languages = supportedLanguages(chain);
        List<String> countries = supportedCountries(chain.marketId());

        // A market that supports no currency cannot transact. Saying so here is
        // more useful than returning a context that fails at the first price.
        if (currencies.values().isEmpty()) {
            throw BusinessException.unprocessable("website_market.no_currency",
                "This Website Market supports no currency at any level");
        }
        if (languages.values().isEmpty()) {
            throw BusinessException.unprocessable("website_market.no_language",
                "This Website Market supports no language at any level");
        }

        Resolved<String> currency = resolveString(currencies,
            choice.currency(), chain.wmCurrency(), () -> wmDefaultCurrency(chain.websiteMarketId()),
            chain.websiteCurrency(), chain.storeCurrency(), platform.getCurrency());

        Resolved<String> language = resolveString(languages,
            choice.language(), chain.wmLanguage(), () -> wmDefaultLanguage(chain.websiteMarketId()),
            chain.websiteLanguage(), chain.storeLanguage(), platform.getLanguage());

        // Country has no website or store level: a country is a property of the
        // Market, and inheriting one from the store would let a market resolve
        // to a country it does not cover.
        Resolved<String> country = resolveCountry(countries, choice.country(),
            chain.marketDefaultCountry());

        return new EffectiveConfiguration(
            chain.storeId(), chain.websiteId(), chain.websiteMarketId(),
            chain.marketId(), chain.marketCode(),
            currency, language, country,
            inherited(chain.websiteGuestCheckout(), platform.isGuestCheckout()),
            inherited(chain.websiteRegistration(), platform.isCustomerRegistration()),
            inherited(chain.websiteCheckout(), platform.isCheckoutEnabled()),
            chain.storeReturnWindow() == null
                ? new Resolved<>(platform.getReturnWindowDays(), ConfigurationSource.PLATFORM)
                : new Resolved<>(chain.storeReturnWindow(), ConfigurationSource.STORE),
            currencies.values(), languages.values(), countries);
    }

    /**
     * The chain walk, in precedence order, skipping anything the market does not
     * support.
     *
     * <p>Skipping rather than adopting is the point: inheriting a store default
     * the market does not offer produces a context the market cannot transact
     * in. When nothing in the chain is supported, the market's own first
     * supported value applies — reported with the set's real source, not with
     * WEBSITE_MARKET regardless.
     *
     * <p>Matching is case-insensitive and returns the <em>stored</em> spelling, so
     * a storefront sending {@code "inr"} or {@code "en-in"} is honoured rather
     * than silently falling back to the market default. Silently ignoring a
     * preference because of letter case is the worst kind of bug here: the
     * customer sees the wrong currency and nothing anywhere reports why.
     */
    private Resolved<String> resolveString(SupportedSet supported,
                                           String customer, String websiteMarket,
                                           Supplier<String> wmSetDefault,
                                           String website, String store, String platformValue) {
        List<String> values = supported.values();
        return canonical(values, customer).map(v -> new Resolved<>(v, ConfigurationSource.CUSTOMER_SELECTION))
            // Lazily evaluated: the WM default-row query only runs when the
            // higher-precedence levels have not already answered.
            .or(() -> canonical(values, websiteMarket).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE_MARKET)))
            .or(() -> canonical(values, wmSetDefault.get()).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE_MARKET)))
            .or(() -> canonical(values, website).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE)))
            .or(() -> canonical(values, store).map(v -> new Resolved<>(v, ConfigurationSource.STORE)))
            .or(() -> canonical(values, platformValue).map(v -> new Resolved<>(v, ConfigurationSource.PLATFORM)))
            .orElseGet(() -> new Resolved<>(values.get(0), supported.source()));
    }

    /**
     * The stored spelling of a candidate, if the set supports it.
     *
     * <p>Returns what the database holds rather than what the caller sent, so
     * everything downstream compares equal to the reference tables.
     */
    private static Optional<String> canonical(List<String> supported, String candidate) {
        if (candidate == null || candidate.isBlank()) return Optional.empty();
        String trimmed = candidate.trim();
        return supported.stream().filter(value -> value.equalsIgnoreCase(trimmed)).findFirst();
    }

    /**
     * Country belongs to the Market, so there is no website or store level to
     * fall through to — only the customer's choice, the market's default, and
     * then the first country the market covers.
     */
    private Resolved<String> resolveCountry(List<String> supported, String customer, String marketDefault) {
        return canonical(supported, customer).map(v -> new Resolved<>(v, ConfigurationSource.CUSTOMER_SELECTION))
            .or(() -> canonical(supported, marketDefault).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE_MARKET)))
            .orElseGet(() -> supported.isEmpty()
                ? new Resolved<>(platform.getCountry(), ConfigurationSource.PLATFORM)
                : new Resolved<>(supported.get(0), ConfigurationSource.WEBSITE_MARKET));
    }

    private static Resolved<Boolean> inherited(Boolean website, boolean platformValue) {
        return website == null
            ? new Resolved<>(platformValue, ConfigurationSource.PLATFORM)
            : new Resolved<>(website, ConfigurationSource.WEBSITE);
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

    private Chain load(UUID websiteMarketId) {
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
            """,
            (rs, n) -> new Chain(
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
