package com.fashion.commerce.inventory.api;

import java.util.UUID;

/**
 * A place a shopper could collect a product from, with what it holds.
 *
 * <p>{@code distanceKm} is null when the search was not geographic — a lookup by
 * store name has no distance, and returning zero would render as "0 km away",
 * which is a claim rather than an absence.
 */
public record StockLocation(UUID warehouseId, String code, String displayName,
                            String line1, String line2, String city, String state,
                            String postalCode, String country, String phone,
                            Double latitude, Double longitude, Double distanceKm,
                            int available, String status) {

    /** OOTB's own vocabulary, which clients branch on directly. */
    public static String statusFor(int available) {
        if (available <= 0) return "outOfStock";
        return available <= 5 ? "lowStock" : "inStock";
    }
}
