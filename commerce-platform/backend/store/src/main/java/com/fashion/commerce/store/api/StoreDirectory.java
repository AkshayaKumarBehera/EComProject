package com.fashion.commerce.store.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Resolves a store code to the store's identity and its locale/currency defaults.
 *
 * <p>Lives in the {@code store} module — every context needs it, but nothing
 * outside this module owns the {@code store} table itself:
 * {@link com.fashion.commerce.shared.context.StoreContext} carries a code (it
 * comes off the request), while every foreign key wants an id.
 *
 * <p>Deliberately JDBC and read-only: exposing a Store entity here would let any
 * module mutate store configuration as a side effect of serving a request.
 */
@Component
public class StoreDirectory {

    private final JdbcTemplate jdbc;

    public StoreDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** The store's own defaults — never the request's preferences. */
    public record StoreRef(UUID id, String code, String defaultLocale, String defaultCurrency) {}

    public Optional<UUID> idForCode(String storeCode) {
        return resolve(storeCode).map(StoreRef::id);
    }

    /**
     * By id rather than code — what a background job holds.
     *
     * <p>An indexer works from a store id it was handed, not from a request
     * header, and looking the code up first only to resolve it back is a round
     * trip that buys nothing.
     */
    public Optional<StoreRef> byId(UUID storeId) {
        return jdbc.query("""
            SELECT id, code, default_locale, default_currency FROM store WHERE id = ?
            """,
            (rs, n) -> new StoreRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("default_locale"), rs.getString("default_currency")),
            storeId).stream().findFirst();
    }

    /**
     * The store a URL's first path segment names, or the default store when the
     * segment names nothing.
     *
     * <p>Falling back rather than 404-ing is deliberate: the segment is also a
     * page path on the default store ({@code /cart}, {@code /search}), so an
     * unrecognised one is far more often an ordinary page than a wrong site.
     * Routing decides whether the rest of the URL exists; this only decides
     * whose catalogue it is read against.
     */
    /**
     * The store that owns this URL segment, and nothing else.
     *
     * <p>{@link #resolveByUrlPath} falls back to the default site, which is
     * right when the path is the last thing left to try. It is wrong when the
     * caller still has other signals to consider: a silent default there would
     * outrank them and the request would answer as the wrong store.
     */
    public Optional<StoreRef> resolveByUrlPathExactly(String urlPath) {
        if (urlPath == null || urlPath.isBlank()) return Optional.empty();
        return jdbc.query("""
            SELECT id, code, default_locale, default_currency
              FROM store WHERE lower(url_path) = lower(?) AND active
            """,
            (rs, n) -> new StoreRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("default_locale"), rs.getString("default_currency")),
            urlPath.trim()).stream().findFirst();
    }

    public Optional<StoreRef> resolveByUrlPath(String urlPath) {
        if (urlPath == null || urlPath.isBlank()) return defaultSite();
        return jdbc.query("""
            SELECT id, code, default_locale, default_currency
              FROM store WHERE lower(url_path) = lower(?) AND active
            """,
            (rs, n) -> new StoreRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("default_locale"), rs.getString("default_currency")),
            urlPath.trim()).stream().findFirst()
            .or(this::defaultSite);
    }

    /** One reachable storefront: what the site switcher offers. */
    public record SiteRef(String storeCode, String name, String urlPath,
                          String defaultCurrency, boolean isDefault) {}

    /**
     * Every store a shopper can actually reach by URL.
     *
     * <p>Stores without a {@code url_path} are excluded rather than listed with
     * a dead link — a marketplace-only or call-centre store has no storefront to
     * send anyone to.
     */
    public List<SiteRef> sites() {
        return jdbc.query("""
            SELECT code, name, url_path, default_currency, is_default
              FROM store WHERE active AND url_path IS NOT NULL ORDER BY name
            """,
            (rs, n) -> new SiteRef(rs.getString("code"), rs.getString("name"),
                rs.getString("url_path"), rs.getString("default_currency"),
                rs.getBoolean("is_default")));
    }

    /**
     * What a bare "/" resolves to.
     *
     * <p>Falls back to the first active store by code when nothing is flagged,
     * rather than returning empty. A fresh installation has no default flag set
     * — the flag is configuration an operator supplies later — and an empty
     * answer here makes the root URL unanswerable, which presents as a dead
     * storefront rather than as the missing setting it actually is. The ordering
     * is deterministic so the fallback cannot change between two requests.
     */
    public Optional<StoreRef> defaultSite() {
        return jdbc.query("""
            SELECT id, code, default_locale, default_currency
              FROM store WHERE active
             ORDER BY is_default DESC, code ASC
             LIMIT 1
            """,
            (rs, n) -> new StoreRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("default_locale"), rs.getString("default_currency")))
            .stream().findFirst();
    }

    public Optional<StoreRef> resolve(String storeCode) {
        return jdbc.query("""
            SELECT id, code, default_locale, default_currency
              FROM store WHERE code = ? AND active
            """,
            (rs, n) -> new StoreRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("default_locale"), rs.getString("default_currency")),
            storeCode).stream().findFirst();
    }

    /**
     * Whether the store actually offers this locale.
     *
     * <p>Consulted before honouring a browser's {@code Accept-Language}: a
     * request preference is a request, not a configuration. Binding an
     * unsupported locale writes it onto carts and orders, where it fails against
     * the locale foreign key — as a browser sending {@code Accept-Language: fr}
     * would have done.
     */
    public boolean supportsLocale(UUID storeId, String locale) {
        Integer n = jdbc.queryForObject(
            "SELECT count(*) FROM store_locale WHERE store_id = ? AND locale = ?",
            Integer.class, storeId, locale);
        return n != null && n > 0;
    }

    /**
     * A store's full configuration.
     *
     * <p>What SAP splits between a BaseSite and a BaseStore is one row here.
     * That is a deliberate simplification rather than an omission: the split
     * exists so several sites can share commercial configuration, and this
     * platform has one storefront per market with its own legal entity, tax
     * registration and settlement account. Two tables that always move together
     * are one table.
     */
    public record StoreProfile(UUID id, String code, String name, String country,
                               String timezone, boolean netPricing,
                               String orderProcessCode, String marketCode,
                               String defaultLocale, String defaultCurrency,
                               String themeCode, String urlPath,
                               List<Language> locales, List<Currency> currencies,
                               String paymentGateway) {}

    /** {@code nativeName} comes from the JDK rather than the database: nobody
     *  should be maintaining a table of what "Hindi" is called in Hindi. */
    public record Language(String isocode, String name, String nativeName, boolean active) {}

    public record Currency(String isocode, String name, String symbol, boolean active) {}

    /**
     * The two checkout switches a request path needs to read, nothing else.
     *
     * <p>A narrow read of its own, because registration and checkout ask on every
     * request and {@code StoreAdminService.find} builds a whole admin view —
     * counts, tax configuration, the lot — to answer one boolean.
     */
    public record CheckoutFlags(boolean captchaCheckEnabled, boolean expressCheckoutEnabled) {}

    public Optional<CheckoutFlags> checkoutFlags(UUID storeId) {
        return jdbc.query("""
            SELECT captcha_check_enabled, express_checkout_enabled
              FROM store WHERE id = ? AND active
            """,
            (rs, n) -> new CheckoutFlags(rs.getBoolean("captcha_check_enabled"),
                rs.getBoolean("express_checkout_enabled")),
            storeId).stream().findFirst();
    }

    public Optional<StoreProfile> profile(UUID storeId) {
        return jdbc.query("""
            SELECT s.id, s.code, s.name, s.country, s.timezone, s.net_pricing,
                   s.order_process_code, s.market_code,
                   s.default_locale, s.default_currency, s.theme_code, s.url_path, ma.gateway
              FROM store s
              LEFT JOIN LATERAL (
                  SELECT merchant_account_id FROM store_merchant_account
                   WHERE store_id = s.id AND active
                   ORDER BY priority ASC LIMIT 1
              ) primary_route ON true
              LEFT JOIN merchant_account ma ON ma.id = primary_route.merchant_account_id
             WHERE s.id = ? AND s.active
            """,
            (rs, n) -> new StoreProfile(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("country"), rs.getString("timezone"),
                rs.getBoolean("net_pricing"), rs.getString("order_process_code"),
                rs.getString("market_code"), rs.getString("default_locale"),
                rs.getString("default_currency"), rs.getString("theme_code"),
                rs.getString("url_path"),
                // The default is folded in rather than assumed present. A store
                // necessarily supports what it defaults to, and returning an
                // empty language list beside a named defaultLanguage is a
                // self-contradictory answer that renders as an empty switcher.
                withDefault(languages(storeId), rs.getString("default_locale")),
                withDefaultCurrency(currencies(storeId), rs.getString("default_currency")),
                rs.getString("gateway")),
            storeId).stream().findFirst();
    }

    /** Every store, for a client discovering which sites exist. */
    public List<UUID> activeStoreIds() {
        return jdbc.queryForList("SELECT id FROM store WHERE active ORDER BY code", UUID.class);
    }

    private static List<Language> withDefault(List<Language> configured, String defaultLocale) {
        if (defaultLocale == null
                || configured.stream().anyMatch(l -> defaultLocale.equals(l.isocode()))) {
            return configured;
        }
        List<Language> all = new ArrayList<>();
        all.add(language(defaultLocale, defaultLocale));
        all.addAll(configured);
        return all;
    }

    private static List<Currency> withDefaultCurrency(List<Currency> configured,
                                                      String defaultCurrency) {
        if (defaultCurrency == null
                || configured.stream().anyMatch(c -> defaultCurrency.equals(c.isocode()))) {
            return configured;
        }
        List<Currency> all = new ArrayList<>();
        all.add(currency(defaultCurrency));
        all.addAll(configured);
        return all;
    }

    private static Language language(String code, String name) {
        java.util.Locale locale = java.util.Locale.forLanguageTag(code);
        return new Language(code, name, locale.getDisplayLanguage(locale), true);
    }

    private static Currency currency(String code) {
        java.util.Currency jdk = java.util.Currency.getInstance(code);
        return new Currency(code, jdk.getDisplayName(),
            jdk.getSymbol(java.util.Locale.forLanguageTag("en-IN")), true);
    }

    private List<Language> languages(UUID storeId) {
        return jdbc.query("""
            SELECT l.code, l.name, l.active FROM store_locale sl
              JOIN locale l ON l.code = sl.locale
             WHERE sl.store_id = ? ORDER BY sl.position, l.code
            """,
            (rs, n) -> {
                Language named = language(rs.getString("code"), rs.getString("name"));
                return new Language(named.isocode(), named.name(), named.nativeName(),
                    rs.getBoolean("active"));
            }, storeId);
    }

    private List<Currency> currencies(UUID storeId) {
        return jdbc.query("SELECT currency FROM store_currency WHERE store_id = ? ORDER BY currency",
            // The currency table holds only a code and a scale; the display name
            // and symbol come from the JDK, which already knows them for every
            // ISO 4217 code and keeps them current.
            (rs, n) -> currency(rs.getString("currency")), storeId);
    }
}
