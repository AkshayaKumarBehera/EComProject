package com.fashion.commerce.sales.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Server-computed cart totals. Clients render these; they never supply them.
 *
 * <p>{@code guestToken} is populated only by {@link CartService#createGuest},
 * and is null on every subsequent read. It is the credential for an anonymous
 * cart, so echoing it from routine reads would spread it through logs and
 * caches for no benefit — whoever is entitled to it already holds it.
 */
public record CartView(UUID id, String currency, String status,
                       List<CartLine> lines,
                       BigDecimal subtotal, BigDecimal discountTotal,
                       BigDecimal taxTotal, BigDecimal deliveryCost,
                       BigDecimal codSurcharge, String deliveryModeCode,
                       UUID deliveryAddressId, String paymentMethod,
                       BigDecimal grandTotal, boolean calculated,
                       String guestToken,
                       String name, String description, java.time.Instant savedAt) {

    public record CartLine(UUID entryId, UUID variantId, String sku, String productCode,
                           String name, String imageUrl,
                           int quantity, BigDecimal unitPrice, BigDecimal taxAmount, BigDecimal lineTotal) {}
}
