package com.fashion.commerce.tax.api;

import com.fashion.commerce.shared.money.Money;

import java.time.Instant;
import java.util.UUID;

public interface TaxCalculator {

    /**
     * Where the goods are going, which is what tax actually follows.
     *
     * <p>Not the market. A market is commercial context and may cover several
     * countries; tax is owed where the parcel lands. The two coincide often
     * enough to be mistaken for each other and diverge exactly where getting it
     * wrong is expensive.
     *
     * <p>{@code region} is the state or province — Indian GST is levied per
     * state, and {@code tax_rate} has carried a region column since it was
     * created.
     */
    record Destination(String country, String region) {

        /**
         * No destination known yet: an anonymous cart with no address.
         *
         * <p>Matches <b>no</b> rate, and so resolves to zero tax. It used to
         * match every rate, which meant the most specific row anywhere in the
         * table won — a cart with no address taxed at some state's rate, chosen
         * by nothing. Callers that can do better should: the cart's market
         * carries a country, and passing it is what turns "unknown" into "the
         * market's own country, country-wide rates only".
         */
        public static final Destination UNKNOWN = new Destination(null, null);

        public boolean isKnown() { return country != null && !country.isBlank(); }
    }


    /**
     * Tax on a gross line for a known destination.
     *
     * <p>Rate selection prefers the most specific match: country and region
     * first, then country alone. A rate for another country never applies —
     * charging Indian GST on a UK delivery is not a rounding error, it is the
     * wrong tax to the wrong authority.
     */
    TaxBreakdown onGrossLine(UUID taxClassId, Money lineTotal, Destination destination, Instant at);
}
