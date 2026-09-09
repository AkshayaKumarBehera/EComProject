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
                               List<Language> locales, List<Currency> currencies,
                               String paymentGateway) {}

    /** {@code nativeName} comes from the JDK rather than the database: nobody
     *  should be maintaining a table of what "Hindi" is called in Hindi. */
    public record Language(String isocode, String name, String nativeName, boolean active) {}

    public record Currency(String isocode, String name, String symbol, boolean active) {}

    public Optional<StoreProfile> profile(UUID storeId) {
        return jdbc.query("""
            SELECT s.id, s.code, s.name, s.country, s.timezone, s.net_pricing,
                   s.order_process_code, s.market_code,
                   s.default_locale, s.default_currency, ma.gateway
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
                rs.getString("default_currency"),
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
