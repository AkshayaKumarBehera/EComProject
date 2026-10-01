package com.fashion.commerce.store.api;

import com.fashion.commerce.shared.context.CommerceContext;

import java.util.Optional;

/**
 * Turns one request's raw signals into a resolved {@link CommerceContext}.
 *
 * <pre>
 * host ─► WebsiteResolver ─► MarketResolver ─► EffectiveCommerceConfigurationResolver
 *                                                          │
 *                                                          ▼
 *                                                  CommerceContext
 * </pre>
 *
 * <p>The single orchestration point, so no business module resolves a website or
 * a market for itself. Two modules resolving independently will eventually
 * disagree — and a disagreement here is a cart priced in one market and checked
 * out in another, which reaches the customer as a wrong charge rather than as an
 * error anyone sees.
 */
public interface CommerceContextResolver {

    /**
     * What the edge knows about a request before anything is resolved.
     *
     * <p>Every field is client-supplied and none is trusted: the host must match
     * a live website, the market must belong to that website, and the currency
     * and language must be supported by the resolved market. Values that fail
     * are dropped in favour of the next source, never adopted.
     *
     * @param storeCode the legacy {@code X-Store} header. Present while clients
     *        that predate websites are still in use; it names a store directly
     *        and resolves no market.
     */
    record RequestSignals(String host, String pathPrefix, String storeCode,
                          String marketSelection, String customerMarketPreference,
                          String currencySelection, String languageSelection,
                          String countrySelection) {

        public static RequestSignals ofHost(String host) {
            return new RequestSignals(host, null, null, null, null, null, null, null);
        }

        public static RequestSignals ofStoreCode(String storeCode) {
            return new RequestSignals(null, null, storeCode, null, null, null, null, null);
        }
    }

    /**
     * @return empty when nothing identifies a scope — no live website claims the
     *         host and no store was named. Empty is a refusal: the caller answers
     *         with a 400 rather than serving a guessed store's catalogue.
     */
    Optional<CommerceContext> resolve(RequestSignals signals);
}
