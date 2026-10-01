package com.fashion.commerce.tax.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Tax rates configured per country inside one Base Store.
 *
 * <p>Platform rates apply everywhere by default. A store that sets its own rate
 * for a tax class in a country replaces the platform's schedule there entirely —
 * see {@link TaxCalculator#onGrossLine(UUID, com.fashion.commerce.shared.money.Money,
 * TaxCalculator.Destination, java.time.Instant, UUID)}.
 *
 * <p>Rates cross this boundary as percentages. They are stored as fractions, and
 * that difference is exactly how 18% once became 1800%; taking a percentage here
 * and converting in one place removes the chance to get it wrong at the edge.
 */
public interface StoreTaxAdminService {

    /** @param ratePercent 18 for 18%. */
    record RateView(UUID id, String region, BigDecimal ratePercent, BigDecimal minItemValue,
                    boolean storeOwned) {}

    /**
     * @param source STORE when this store's own rates apply, PLATFORM when the
     *        platform's do, NONE when neither exists — the class is taxed at 0
     *        in this country, which is worth seeing rather than assuming.
     * @param platformRates shown even when overridden, so an operator can see
     *        what they are replacing.
     */
    record ClassRates(String taxClassCode, String taxClassName, String source,
                      List<RateView> effective, List<RateView> platformRates) {}

    List<ClassRates> ratesFor(UUID storeId, String country);

    /**
     * @param region null for a country-wide rate.
     * @param minItemValue the per-item value above which this rate applies;
     *        null or 0 for every value.
     */
    UUID addRate(UUID storeId, String taxClassCode, String country, String region,
                 BigDecimal ratePercent, BigDecimal minItemValue);

    /** Removes one of this store's own rates. Platform rates cannot be removed here. */
    void removeRate(UUID storeId, UUID rateId);
}
