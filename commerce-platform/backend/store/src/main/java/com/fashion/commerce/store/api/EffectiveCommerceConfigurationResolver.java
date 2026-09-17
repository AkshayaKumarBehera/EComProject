package com.fashion.commerce.store.api;

import java.util.List;
import java.util.UUID;

/**
 * The one place configuration inheritance lives.
 *
 * <pre>
 * Platform → Store → Website → WebsiteMarket → validated customer selection
 * </pre>
 *
 * <p>Every property resolves to the first level that supplies it, and absence
 * means inherit: a null column or a missing join-table row set defers to the
 * parent. Values are never copied down into child records, so changing a store
 * default changes every market that has not overridden it — which is the only
 * reason to have a hierarchy at all.
 *
 * <p><b>This type exists to stop the chain being written anywhere else.</b> A
 * cascade like {@code if (wm.currency != null) … else if (website.currency !=
 * null) … else store.currency} must not appear in a controller, a service, a
 * repository or an Angular component. When it lives in five places it is wrong
 * in two of them, and the two are found by a customer.
 *
 * <p>Each value carries the level it came from, because "why is this market
 * showing USD" has to be answerable in the back office without reading this
 * class's source.
 */
public interface EffectiveCommerceConfigurationResolver {

    /** Where a resolved value came from. */
    enum ConfigurationSource { PLATFORM, STORE, WEBSITE, WEBSITE_MARKET, CUSTOMER_SELECTION }

    /** A value and the level that supplied it. */
    record Resolved<T>(T value, ConfigurationSource source) {}

    /**
     * What the shopper asked for. Any field may be null, meaning "no preference".
     *
     * <p>Never trusted: each field is checked against what the WebsiteMarket
     * actually supports, and an unsupported preference is skipped rather than
     * rejected — a stale preference from a market that has since dropped a
     * language is not an attack, it is a customer whose configuration moved.
     */
    record CustomerSelection(String currency, String language, String country) {
        public static final CustomerSelection NONE = new CustomerSelection(null, null, null);
    }

    /**
     * The effective commercial configuration for one WebsiteMarket.
     *
     * <p>The supported lists are what the storefront's selectors offer and what
     * every validation checks against — they are the market's own sets after
     * inheritance, not the platform's.
     */
    record EffectiveConfiguration(
        UUID storeId, UUID websiteId, UUID websiteMarketId, UUID marketId, String marketCode,
        Resolved<String> currency,
        Resolved<String> language,
        Resolved<String> country,
        Resolved<Boolean> guestCheckout,
        Resolved<Boolean> customerRegistration,
        Resolved<Boolean> checkoutEnabled,
        Resolved<Integer> returnWindowDays,
        List<String> supportedCurrencies,
        List<String> supportedLanguages,
        List<String> supportedCountries) {}

    /**
     * Resolves the full chain for a WebsiteMarket a shopper is allowed to reach.
     *
     * <p>Refuses anything not live: the Website, the Market and the WebsiteMarket
     * must all be ACTIVE. A draft market is configuration in progress and an
     * archived one is history; serving either would expose prices and assortment
     * from a market nobody published.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if the
     *         WebsiteMarket does not exist; 409 if any level of the chain is not
     *         active; 422 if the resolved configuration is unusable — a market
     *         supporting no currency at all cannot trade, and saying so is more
     *         useful than returning a context that fails at the first price.
     */
    EffectiveConfiguration resolve(UUID websiteMarketId, CustomerSelection selection);

    /** Convenience for callers with no customer preference to apply. */
    default EffectiveConfiguration resolve(UUID websiteMarketId) {
        return resolve(websiteMarketId, CustomerSelection.NONE);
    }

    /**
     * The same resolution with the lifecycle gate lifted — back office only.
     *
     * <p>Readiness has to inspect a market <em>before</em> activating it, and the
     * effective-configuration screen has to show a draft market what it would
     * resolve to. Gating those on ACTIVE would make activation depend on being
     * already active, which is the circular dependency §35 warns against.
     *
     * <p>Deliberately a separate method rather than a boolean flag, so that
     * bypassing the gate is visible at every call site. Never call this from a
     * storefront path.
     */
    EffectiveConfiguration resolveForConfiguration(UUID websiteMarketId);
}
