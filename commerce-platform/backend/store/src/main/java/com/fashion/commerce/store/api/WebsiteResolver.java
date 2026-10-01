package com.fashion.commerce.store.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the Website a request is addressed to, from its host.
 *
 * <p>Host is the entry point because a website <em>is</em> its domain: that is
 * what a customer typed, what a search engine indexed and what a shared link
 * carries. Everything downstream — market, currency, assortment, prices —
 * follows from it.
 *
 * <h2>The host is attacker-controlled</h2>
 *
 * Three rules, and none is optional:
 *
 * <ul>
 *   <li>An unknown host resolves to <b>nothing</b>, never to a default website.
 *       Falling back would let a forged {@code Host} header reach a website the
 *       request was never routed to.</li>
 *   <li>Only websites in a live lifecycle state are reachable. A draft website is
 *       configuration in progress; an archived one is history.</li>
 *   <li>A client may ask for a <em>market</em>. It may never ask for a website —
 *       no request parameter selects one.</li>
 * </ul>
 */
public interface WebsiteResolver {

    /** Identity only; configuration is resolved separately and per market. */
    record WebsiteRef(UUID id, UUID storeId, UUID channelId, String code, String domain) {}

    /**
     * @param host the request's {@code Host}, with any port stripped by the caller
     *             or by this method — {@code shop.example.com:8443} and
     *             {@code shop.example.com} are the same website.
     * @return empty when no live website claims that host. Empty is a refusal,
     *         not an invitation to pick a default.
     */
    Optional<WebsiteRef> resolveByHost(String host);

    /**
     * The website a first path segment names, for single-host deployments that
     * serve several stores from one domain.
     *
     * <p>Strictly a fallback. Host resolution is authoritative whenever a website
     * claims the host: two mechanisms that can both answer "which site" will
     * eventually disagree, and the host is the one the customer and the search
     * engine actually saw.
     */
    Optional<WebsiteRef> resolveByPathPrefix(String prefix);

    /**
     * The website of a store that was named directly, for clients that speak
     * {@code X-Store} rather than addressing a domain.
     *
     * <p>Exists so that those clients are not permanently market-blind: without
     * it, naming a store resolves a store and stops, and every market, currency
     * and price below it is unreachable.
     *
     * <p><b>Returns empty when the store has more than one live website.</b> Two
     * websites on one store are two different storefronts — potentially different
     * markets, currencies and assortments — and picking one by row order would
     * quietly serve a shopper the wrong one. Ambiguity is reported as "no
     * website", and the caller stays with the store-only context it had before.
     */
    Optional<WebsiteRef> resolveByStore(UUID storeId);
}
