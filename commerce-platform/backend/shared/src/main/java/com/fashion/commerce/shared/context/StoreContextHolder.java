package com.fashion.commerce.shared.context;

import java.util.Optional;

/** Request-scoped holder. Populated by StoreContextFilter, cleared after the request. */
public final class StoreContextHolder {

    private static final ThreadLocal<StoreContext> CURRENT = new ThreadLocal<>();

    private StoreContextHolder() {}

    public static void set(StoreContext ctx) { CURRENT.set(ctx); }

    public static Optional<StoreContext> find() { return Optional.ofNullable(CURRENT.get()); }

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 400 — a missing
     *         store header is the caller's mistake, not a server fault, and
     *         returning 500 for it sends the wrong signal to clients and to alerting.
     */
    public static StoreContext require() {
        return find().orElseThrow(() -> com.fashion.commerce.shared.error.BusinessException
            .badRequest("store.required", "The X-Store header is required"));
    }

    public static void clear() { CURRENT.remove(); }
}
