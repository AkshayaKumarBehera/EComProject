package com.fashion.commerce.delivery.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Shipping methods configured per country inside one Base Store.
 *
 * <p>Two things vary by country: whether a method is offered at all, and what
 * it costs. Both fall back to the store-wide configuration when a country says
 * nothing, so only the exceptions are ever stored.
 */
public interface StoreDeliveryAdminService {

    /** One country a store sells into, with the currency its market prices in. */
    record StoreCountry(String country, String currency, String marketCode) {}

    /** One price tier: from this order value upward, delivery costs this much. */
    record Rung(BigDecimal minOrderValue, BigDecimal cost) {}

    /**
     * @param availability OFFERED or NOT_OFFERED when this country overrides;
     *        INHERIT when it follows the store-wide setting.
     * @param offered whether checkout will actually offer it here — the answer
     *        after inheritance, which is what an operator needs to see.
     * @param ratesSource COUNTRY when this country has its own price tiers,
     *        STORE when it uses the store-wide ones, NONE when neither exists in
     *        this currency (so the method cannot be priced here).
     */
    record CountryMethod(String modeCode, String name, int leadTimeDays,
                         String availability, boolean offered, String ratesSource,
                         String currency, List<Rung> rungs) {}

    /** Countries this store sells into: its delivery countries and its markets'. */
    List<StoreCountry> countriesFor(UUID storeId);

    /** Every active method as it stands for one country of one store. */
    List<CountryMethod> methodsFor(UUID storeId, String country, String currency);

    /** @param offered null returns the country to the store-wide setting. */
    void setAvailability(UUID storeId, String modeCode, String country, Boolean offered,
                         String actor);

    /**
     * Replaces this country's price tiers for a method, whole.
     *
     * <p>An empty list removes them, returning the country to the store-wide
     * tiers. Replacing rather than editing one tier at a time is what keeps a
     * ladder coherent: a tier list is only meaningful as a whole.
     */
    void replaceRates(UUID storeId, String modeCode, String country, String currency,
                      List<Rung> rungs);
}
