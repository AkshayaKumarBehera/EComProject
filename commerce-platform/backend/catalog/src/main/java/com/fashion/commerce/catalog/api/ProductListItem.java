package com.fashion.commerce.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * A product as a listing tile.
 *
 * <p>This exists because {@link ProductSummary} does not carry a name, an image
 * or a price, so rendering a grid from it meant one detail call per tile. Those
 * three fields are the entire reason a listing endpoint is separate from a
 * detail endpoint.
 *
 * <p>{@code imageUrl} rather than a storage key: a tile has to render an image,
 * and asking every caller to know the CDN layout is how half of them end up
 * building it slightly differently.
 *
 * <p>{@code averageRating} is decimal, not whole. Rounding 4.3 to 4 throws away
 * the only part of a rating shoppers actually compare between two products.
 *
 * <p>Price is a range rather than a figure: a style whose SKUs differ must show
 * "from ₹X", or the tile disagrees with the product page.
 */
public record ProductListItem(UUID id, String code, String name, String brandName,
                              String imageUrl, List<String> swatches,
                              BigDecimal priceFrom, BigDecimal priceTo,
                              BigDecimal highestMrp, boolean priceVaries,
                              BigDecimal averageRating, int reviewCount) {}
