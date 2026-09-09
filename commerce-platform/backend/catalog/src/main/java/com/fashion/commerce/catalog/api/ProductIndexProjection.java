package com.fashion.commerce.catalog.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything a search document needs about one product, in one object.
 *
 * <p>Purpose-shaped for indexing rather than assembled by the indexer from six
 * separate calls. A search index is rebuilt for the whole catalogue whenever the
 * engine changes or the mapping is altered, and at ten thousand products the
 * difference between one batched query and forty thousand round trips is the
 * difference between a coffee and an outage.
 *
 * <p>Category codes carry the ancestors, not just the pinned category. A shopper
 * filtering "Women" expects the kurta pinned to "Kurtas" to appear, and
 * flattening the ancestry at index time is what makes that one containment check
 * instead of a recursive query per search.
 */
public record ProductIndexProjection(UUID productId, String code, String name,
                                     String summary, String description, String brand,
                                     String imageKey, List<String> swatches, List<String> sizes,
                                     List<String> categoryCodes, List<String> categoryNames,
                                     List<String> collectionCodes, List<String> collectionNames,
                                     Map<String, List<String>> attributes,
                                     BigDecimal priceFrom, BigDecimal priceTo,
                                     BigDecimal highestMrp,
                                     BigDecimal rating, int reviewCount,
                                     Instant createdAt, List<UUID> variantIds) {}
