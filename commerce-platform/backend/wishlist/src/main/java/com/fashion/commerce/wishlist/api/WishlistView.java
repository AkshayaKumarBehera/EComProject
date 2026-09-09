package com.fashion.commerce.wishlist.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A wishlist ready to render.
 *
 * <p>Prices are resolved fresh on every read rather than stored at save time.
 * A saved item is a shopping intent, and showing last month's price would
 * mislead in exactly the situation the list exists for — a customer coming back
 * to see whether something has gone on sale.
 */
public record WishlistView(UUID id, String name, List<WishlistItem> items) {

    public record WishlistItem(UUID entryId, String productCode, String productName,
                               String imageUrl, UUID variantId, String variantSku,
                               BigDecimal price, BigDecimal mrp, Integer discountPercent,
                               boolean available, Instant addedAt) {}
}
