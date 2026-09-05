package com.fashion.commerce.pricing.api;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Rolls per-variant prices up to a style.
 *
 * <p>Takes variant ids rather than a product, so pricing stays independent of
 * catalog: the caller — a storefront facade that already loaded the style — is
 * the only place that needs to know both.
 */
public interface PriceRangeService {

    /**
     * @param template a query carrying currency, store, segments, quantity and
     *                 instant; its {@code variantId} is ignored and substituted
     * @param variantIds the style's sellable SKUs; empty falls back to the
     *                   style-level price
     */
    Optional<PriceRange> rangeFor(PriceQuery template, Collection<UUID> variantIds);
}
