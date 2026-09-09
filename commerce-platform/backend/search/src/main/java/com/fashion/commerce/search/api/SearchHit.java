package com.fashion.commerce.search.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * One result tile, served entirely from the index.
 *
 * <p>Everything a grid renders is here, so a result page costs one read. The
 * listing this replaces resolved a price range, a swatch set and a primary image
 * per product across several tables; at ten thousand products that is the
 * difference between a page and a timeout.
 */
public record SearchHit(UUID productId, String code, String name, String brand,
                        String imageUrl, List<String> swatches,
                        BigDecimal priceFrom, BigDecimal priceTo, BigDecimal highestMrp,
                        boolean priceVaries, BigDecimal rating, int reviewCount,
                        boolean inStock) {}
