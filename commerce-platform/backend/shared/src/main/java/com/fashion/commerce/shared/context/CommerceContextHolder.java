package com.fashion.commerce.shared.context;

import java.util.Optional;

/**
 * The one request-scoped holder of commercial scope.
 *
 * <p>{@link StoreContextHolder} reads from this rather than keeping its own
 * ThreadLocal. Two holders would be two sources of truth for the same request,
 * and the failure mode of drift is not a wrong label — it is a cart priced
 * against one market and checked out against another.
 */
public final class CommerceContextHolder {

    private static final ThreadLocal<CommerceContext> CURRENT = new ThreadLocal<>();

    private CommerceContextHolder() {}

    public static void set(CommerceContext context) { CURRENT.set(context); }

    public static Optional<CommerceContext> find() { return Optional.ofNullable(CURRENT.get()); }

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 400 — an
     *         unresolvable scope is the caller's mistake, not a server fault.
     */
    public static CommerceContext require() {
        return find().orElseThrow(() -> com.fashion.commerce.shared.error.BusinessException
            .badRequest("store.required", "The X-Store header is required"));
    }

    /**
     * The resolved market, for callers that genuinely need one.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 400 when the
     *         request resolved a store but no market — the legacy header path.
     *         Failing here is better than defaulting: a guessed market prices
     *         the cart in the wrong currency and nothing reports it.
     */
    public static CommerceContext requireMarket() {
        CommerceContext context = require();
        if (!context.hasMarket()) {
            throw com.fashion.commerce.shared.error.BusinessException.badRequest(
                "market.required", "This request did not resolve a market");
        }
        return context;
    }

    public static void clear() { CURRENT.remove(); }
}
