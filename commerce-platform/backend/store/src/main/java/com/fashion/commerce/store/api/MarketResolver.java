package com.fashion.commerce.store.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Chooses which of a Website's Markets a request operates in.
 *
 * <p>Candidates are tried in precedence order and <b>every one is validated</b>
 * against the website before it is accepted:
 *
 * <ol>
 *   <li>explicit storefront selection</li>
 *   <li>the signed-in customer's persisted preference</li>
 *   <li>a session/context preference</li>
 *   <li>the website's default market</li>
 * </ol>
 *
 * <p>A candidate that fails validation falls through to the next source rather
 * than failing the request: a saved preference for a market that has since been
 * archived is a customer whose configuration moved, not an attack. If every
 * source fails the request has no market, and that is reported rather than
 * guessed.
 *
 * <p>IP geolocation is deliberately absent. It may later <em>suggest</em> a
 * market in the storefront, but it must never select one: a VPN, a corporate
 * proxy or a mobile carrier's egress would silently change a shopper's prices
 * and currency, and the shopper has no way to see why.
 */
public interface MarketResolver {

    /**
     * A market as configured on one website.
     *
     * @param marketName the operator-facing name, carried because the storefront's
     *        market switcher has to label its options with something a shopper
     *        recognises — a code like {@code EU-WEST} is not that.
     */
    record MarketRef(UUID websiteMarketId, UUID marketId, String marketCode, String marketName,
                     String urlPrefix, List<String> countries, boolean isDefault) {}

    /**
     * Candidate market codes in precedence order; nulls and blanks are skipped.
     *
     * <p>Codes rather than ids: these come from a storefront and a stored
     * preference, and a stable business code survives a database restore where
     * a surrogate id need not.
     */
    record MarketCandidates(String explicitSelection, String customerPreference,
                            String sessionPreference) {
        public static final MarketCandidates NONE = new MarketCandidates(null, null, null);

        public List<String> inPrecedenceOrder() {
            return java.util.stream.Stream.of(explicitSelection, customerPreference, sessionPreference)
                .filter(candidate -> candidate != null && !candidate.isBlank())
                .toList();
        }
    }

    /**
     * @return the first candidate that is a live market of this website, else the
     *         website's default market, else empty.
     */
    Optional<MarketRef> resolve(UUID websiteId, MarketCandidates candidates);

    /** Every market a shopper may switch to on this website — the switcher's options. */
    List<MarketRef> availableMarkets(UUID websiteId);
}
