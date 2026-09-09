package com.fashion.commerce.occ;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

/**
 * Presentation rules the OCC surface shares.
 *
 * <p>Extracted because the search page and the product-detail endpoint must
 * format a price identically. Two independent copies drift, and a shopper who
 * sees ₹1,299 on a tile and ₹1299.0000 on the page has been shown a defect.
 */
public final class OccProductMapper {

    private OccProductMapper() {}

    /**
     * The price as a client will print it, verbatim.
     *
     * <p>Indian digit grouping places separators at two-digit intervals above
     * the hundreds — ₹1,23,456, not ₹123,456 — and the stored scale of four
     * decimals has to go, because nobody prices a kurta at ₹1299.0000.
     */
    public static String formatted(BigDecimal amount) {
        if (amount == null) return null;
        NumberFormat rupees = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
        rupees.setCurrency(Currency.getInstance("INR"));
        boolean whole = amount.stripTrailingZeros().scale() <= 0;
        rupees.setMinimumFractionDigits(whole ? 0 : 2);
        rupees.setMaximumFractionDigits(whole ? 0 : 2);
        return rupees.format(amount);
    }

    /** Kilometres as a client prints them; a store 400 m away is not "0.4 km". */
    public static String formattedDistance(Double km) {
        if (km == null) return null;
        return km < 1 ? Math.round(km * 1000) + " m" : String.format("%.1f km", km);
    }

    /**
     * This platform's reference types in OOTB's vocabulary.
     *
     * <p>Mapped rather than renamed at the source: the internal names describe
     * what a merchandiser means — COMPLETE_THE_LOOK is a styling decision, not
     * an accessory relationship — and flattening them to OOTB's older enum
     * inside the catalogue would lose that distinction everywhere, to satisfy
     * one compatibility endpoint.
     */
    public static String referenceTypeOut(String internal) {
        return switch (internal) {
            case "CROSS_SELL"        -> "CROSSELLING";
            case "UP_SELL"           -> "UPSELLING";
            case "ACCESSORY"         -> "ACCESSORIES";
            case "COMPLETE_THE_LOOK" -> "OTHERS";
            default                  -> internal;   // SIMILAR is the same word in both
        };
    }

    /** The inverse, for a client filtering by OOTB type names. */
    public static String referenceTypeIn(String occ) {
        return switch (occ.toUpperCase()) {
            case "CROSSELLING" -> "CROSS_SELL";
            case "UPSELLING"   -> "UP_SELL";
            case "ACCESSORIES" -> "ACCESSORY";
            case "OTHERS"      -> "COMPLETE_THE_LOOK";
            default            -> occ.toUpperCase();
        };
    }
}
