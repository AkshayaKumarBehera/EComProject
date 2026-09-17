package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One price a merchandiser wants to put on sale.
 *
 * <p>Mirrors the dimensions {@code price_row} actually has — currency, store,
 * segment, quantity break and a validity window — because a price that ignores
 * them is not a price, it is a number. A promotional price for one store over
 * one weekend and a base price with no end date are the same command with
 * different fields set.
 *
 * <p>{@code validFrom}/{@code validTo} form a half-open interval: valid from the
 * instant it starts, up to but not including the instant it ends. That is what
 * {@code PriceRow.isValidAt} implements, and it is what lets one price end at
 * exactly the moment the next begins with no gap and no overlap.
 */
public record PriceCommand(BigDecimal amount, BigDecimal mrp, String currency,
                           UUID storeId, UUID marketId, UUID segmentId, int minQty,
                           Instant validFrom, Instant validTo) {

    public PriceCommand {
        minQty = minQty < 1 ? 1 : minQty;
    }

    /** The common case: a base price in one currency, no window, no targeting. */
    public static PriceCommand of(String currency, BigDecimal amount, BigDecimal mrp) {
        return new PriceCommand(amount, mrp, currency, null, null, null, 1, null, null);
    }

    /** Targets this price at one market; a market price outranks a store-wide one. */
    public PriceCommand inMarket(UUID marketId) {
        return new PriceCommand(amount, mrp, currency, storeId, marketId, segmentId, minQty,
                                validFrom, validTo);
    }

    public PriceCommand inStore(UUID storeId) {
        return new PriceCommand(amount, mrp, currency, storeId, marketId, segmentId, minQty, validFrom, validTo);
    }

    public PriceCommand forSegment(UUID segmentId) {
        return new PriceCommand(amount, mrp, currency, storeId, marketId, segmentId, minQty, validFrom, validTo);
    }

    public PriceCommand between(Instant from, Instant to) {
        return new PriceCommand(amount, mrp, currency, storeId, marketId, segmentId, minQty, from, to);
    }

    public PriceCommand fromQuantity(int minQty) {
        return new PriceCommand(amount, mrp, currency, storeId, marketId, segmentId, minQty, validFrom, validTo);
    }
}
