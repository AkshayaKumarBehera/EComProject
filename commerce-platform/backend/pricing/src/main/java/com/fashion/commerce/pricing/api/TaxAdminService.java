package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * GST slabs and the rate schedule within each — the classification
 * {@code product.tax_class_id} points at, and the rates
 * {@link TaxCalculator} resolves against. Nothing in this codebase wrote
 * either before this; both existed only as a foreign key and a test
 * fixture's raw constructor call.
 *
 * <p>A rate is never edited or withdrawn, only added with its own validity
 * window — the same append-only reasoning {@code PriceMaintenanceService}
 * already applies to prices: what a slab charged last Tuesday is the
 * answer to a tax query, and a mutated row destroys that answer.
 */
public interface TaxAdminService {

    record TaxClassView(UUID id, String code, String name, String hsnCode) {}

    record TaxRateView(UUID id, UUID taxClassId, String country, String region, BigDecimal rate,
                       BigDecimal minItemValue, Instant validFrom, Instant validTo) {}

    List<TaxClassView> listClasses();

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    TaxClassView createClass(String code, String name, String hsnCode);

    /** @throws com.fashion.commerce.shared.error.BusinessException if no tax class has this code */
    void renameClass(String code, String name, String hsnCode);

    /** Every rate ever written for this class, newest validFrom first. */
    List<TaxRateView> ratesFor(String taxClassCode);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the tax class code is unknown */
    TaxRateView addRate(String taxClassCode, String country, String region, BigDecimal rate,
                        BigDecimal minItemValue, Instant validFrom, Instant validTo);
}
