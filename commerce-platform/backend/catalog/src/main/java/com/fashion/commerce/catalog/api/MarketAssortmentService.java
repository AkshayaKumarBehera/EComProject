package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * Taking a product out of one market, and putting it back.
 *
 * <p>Deliberately not called "publishing", which is what the store and website
 * equivalents do. Those are additive: a product is invisible until somebody
 * publishes it. This is subtractive — {@code product_market} can withdraw a
 * product from a market but never introduce one the store has not published,
 * so effective availability stays
 * {@code product_store.visible AND NOT withdrawn here}.
 *
 * <p>That asymmetry is the point. A market misconfiguration can hide something
 * that should have sold, which is recoverable. It can never expose something
 * unreleased, which is not.
 */
public interface MarketAssortmentService {

    /**
     * Removes a product from one market's assortment.
     *
     * @param actor recorded on the row: "why is this missing in the UK" is asked
     *        weeks later, and the answer has to name somebody.
     */
    void withdraw(String productCode, UUID marketId, String actor);

    /** Returns it to the market, clearing who withdrew it and when. */
    void restore(String productCode, UUID marketId);
}
