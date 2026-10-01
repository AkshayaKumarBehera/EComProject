package com.fashion.commerce.store.domain;

/**
 * The caches that sit in front of commerce-context resolution (§38).
 *
 * <p>Every request binds a context before it does anything else, and that walk —
 * store, website, market, then the four-level configuration chain with its
 * supported sets — measured at <b>21 queries against the configuration tables on
 * every storefront request</b> before a single line of page data was fetched.
 * That is what these caches remove.
 *
 * <h2>Nothing the caller controls is ever a cache key</h2>
 *
 * Keys are a host, a store id, a website id or a website-market id. A shopper's
 * market code, currency and language never appear in one: they are matched in
 * memory against the cached set. A cache keyed on client input is a cache an
 * attacker can churn, evicting the entries that were doing the work.
 *
 * <h2>Staleness is bounded twice</h2>
 *
 * <ul>
 *   <li><b>Eviction</b> — every write in the store module's own admin services
 *       clears these outright. That is the choke point through which all
 *       configuration changes pass, whichever façade or controller calls them,
 *       so an operator's change takes effect on the next request.</li>
 *   <li><b>A short TTL</b> — the safety net for anything that ever changes these
 *       tables without going through those services (a migration, a manual fix,
 *       another instance of this application). Without it, a missed eviction is
 *       permanent, and a market that was turned off keeps selling forever.</li>
 * </ul>
 *
 * <p>Clearing all entries rather than the affected key is deliberate.
 * Configuration writes are rare and reads are constant, so the cost of over-
 * eviction is a few extra queries; the cost of a missed targeted eviction is a
 * shopper priced in a market an operator has already changed.
 */
public final class CommerceConfigurationCaches {

    /** Host, path prefix and store id → the website that claims it. */
    public static final String WEBSITES = "commerce.websites";

    /** Website id → its live markets, in precedence order. */
    public static final String MARKETS = "commerce.markets";

    /** WebsiteMarket id → the resolved chain and its supported sets, before any selection. */
    public static final String CONFIGURATION = "commerce.configuration";

    /**
     * Every cache a configuration write invalidates, for callers that clear them
     * programmatically. Annotations cannot reference an array constant, so
     * {@link EvictsCommerceConfiguration} carries its own copy of this list —
     * the two must be changed together when a cache is added.
     */
    public static final String[] ALL = { WEBSITES, MARKETS, CONFIGURATION };

    private CommerceConfigurationCaches() {}
}
