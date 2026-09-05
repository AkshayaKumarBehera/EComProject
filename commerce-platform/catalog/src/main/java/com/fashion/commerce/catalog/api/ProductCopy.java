package com.fashion.commerce.catalog.api;

/**
 * The localized words on a product page.
 *
 * <p>Separate from {@link ProductSummary} because a summary is carried around by
 * wishlists, order lines and listing tiles, none of which want a paragraph of
 * description. The PDP is the only caller that needs the full copy, so it is the
 * only one that pays for it.
 *
 * <p>{@code summary} and {@code description} may be null. A product with no copy
 * is a merchandising gap, not an error — it still has a price and can still be
 * bought — so the page renders without them rather than refusing to load.
 */
public record ProductCopy(String name, String summary, String description) {}
