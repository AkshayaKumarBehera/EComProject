package com.fashion.commerce.shared.context;

import java.util.Currency;
import java.util.Locale;
import java.util.UUID;

/**
 * The resolved commercial scope of one request.
 *
 * <p>Widens {@link StoreContext}, which carried a store code, a locale and a
 * currency — enough while a store was the only scope that existed. One website
 * serving several countries needs the market too, and everything that keys off
 * it: a price, an assortment, a promotion and a delivery option are all answers
 * to "which market", not "which store".
 *
 * <p>Resolved once per request, at the edge. Nothing downstream re-derives it:
 * a module that resolved its own website would disagree with the one that
 * resolved the cart, and the disagreement would surface as a customer being
 * charged in the wrong currency.
 *
 * <p>This is a resolved scope, not a request bag. If catalog, pricing,
 * promotion, inventory, search, content, cart, checkout, tax, payment and
 * delivery do not all need a field, it does not belong here.
 */
public record CommerceContext(
    UUID storeId,
    UUID websiteId,
    UUID marketId,
    /**
     * The Market <em>as configured on this Website</em>, which is the key every
     * per-market override hangs off: currencies, languages, payment and delivery
     * methods, sourcing warehouses and promotions are all keyed by it rather
     * than by the reusable market.
     */
    UUID websiteMarketId,
    UUID channelId,
    /** Null until a catalog entity exists — see the multi-country gap analysis §17. */
    UUID catalogId,
    /** Null until a catalog entity exists. */
    UUID catalogVersionId,
    String storeCode,
    /**
     * The Website's own code.
     *
     * <p>Carried rather than re-queried from {@code websiteId}, because the
     * callers that need it — content scoping, audit lines, diagnostics — are on
     * request paths that already resolved it once. Null on a store-only context,
     * where no website was identified.
     */
    String websiteCode,
    String marketCode,
    String country,
    String currency,
    String language
) {

    public CommerceContext {
        if (storeCode == null || storeCode.isBlank()) {
            throw new IllegalArgumentException("storeCode is required");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("currency is required");
        }
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("language is required");
        }
    }

    /**
     * The narrower view the platform read before markets existed.
     *
     * <p>Derived rather than stored: two copies of the same scope drift, and a
     * drifted scope is a cross-market data leak rather than a cosmetic bug.
     */
    public StoreContext asStoreContext() {
        return new StoreContext(storeCode, Locale.forLanguageTag(language), Currency.getInstance(currency));
    }

    /**
     * Whether a market was actually resolved.
     *
     * <p>False on the legacy {@code X-Store} path, which names a store and knows
     * nothing about websites or markets. Callers that need a market must check
     * rather than assume, for as long as that path exists.
     */
    public boolean hasMarket() {
        return marketId != null;
    }

    /** The store-only scope a request carries when it named a store directly. */
    public static CommerceContext ofStore(UUID storeId, String storeCode,
                                          String country, String currency, String language) {
        // storeCode, then a null websiteCode and marketCode: a store-only context
        // identifies neither.
        return new CommerceContext(storeId, null, null, null, null, null, null,
            storeCode, null, null, country, currency, language);
    }
}
