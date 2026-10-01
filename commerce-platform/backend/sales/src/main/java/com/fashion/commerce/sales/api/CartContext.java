package com.fashion.commerce.sales.api;

import com.fashion.commerce.shared.context.CommerceContext;

import java.util.UUID;

/**
 * The commercial context a cart is created in.
 *
 * <p>Carried as one value rather than four more parameters on each {@code create}
 * overload: the four move together, and a signature that lets a caller pass a
 * market without the website it belongs to invites exactly the mismatch the
 * cart exists to detect.
 *
 * <p>Every field may be null. A request that resolved only a store — the legacy
 * {@code X-Store} path — has no market, and that is a supported contract rather
 * than an error: such a cart prices store-wide, as it always did.
 */
public record CartContext(UUID websiteId, UUID marketId, UUID websiteMarketId,
                          UUID channelId, String country) {

    /** No market resolved; the cart prices store-wide. */
    public static final CartContext NONE = new CartContext(null, null, null, null, null);

    /** Adapts the request-scoped context, so callers do not unpack it themselves. */
    public static CartContext from(CommerceContext context) {
        return context == null
            ? NONE
            : new CartContext(context.websiteId(), context.marketId(),
                context.websiteMarketId(), context.channelId(), context.country());
    }

    public boolean hasMarket() { return marketId != null; }
}
