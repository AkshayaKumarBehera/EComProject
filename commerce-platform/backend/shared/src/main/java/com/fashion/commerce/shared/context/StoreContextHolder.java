package com.fashion.commerce.shared.context;

import java.util.Optional;

/**
 * Request-scoped store view, kept for the callers that only need a store.
 *
 * <p>No longer holds anything of its own: it is a view over
 * {@link CommerceContextHolder}, which is the single source of a request's
 * commercial scope. Keeping a second ThreadLocal here would let the two drift,
 * and a drifted scope prices a cart against one market and checks it out
 * against another.
 *
 * <p>New code should read {@link CommerceContextHolder} directly — it carries
 * the website and market this one cannot express. This type stays because a
 * dozen controllers across six modules read it, and migrating them all in the
 * same change as introducing the market would put the riskiest edit in the
 * noisiest commit.
 */
public final class StoreContextHolder {

    private StoreContextHolder() {}

    /** Populates the shared holder; the store view is derived on read. */
    public static void set(StoreContext ctx) {
        CommerceContextHolder.set(CommerceContext.ofStore(null, ctx.storeCode(), null,
            ctx.currency().getCurrencyCode(), ctx.locale().toLanguageTag()));
    }

    public static Optional<StoreContext> find() {
        return CommerceContextHolder.find().map(CommerceContext::asStoreContext);
    }

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 400 — a missing
     *         store header is the caller's mistake, not a server fault, and
     *         returning 500 for it sends the wrong signal to clients and to alerting.
     */
    public static StoreContext require() {
        return CommerceContextHolder.require().asStoreContext();
    }

    public static void clear() { CommerceContextHolder.clear(); }
}
