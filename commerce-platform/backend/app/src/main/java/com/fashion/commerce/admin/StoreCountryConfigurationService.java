package com.fashion.commerce.admin;

import com.fashion.commerce.delivery.api.StoreDeliveryAdminService;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService.Rung;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.tax.api.StoreTaxAdminService;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-country shipping and tax writes for a Base Store, with the audit row in
 * the same transaction.
 *
 * <p>Both are worth auditing in particular. A shipping price changes what every
 * shopper in a country pays at checkout, and a tax rate changes what is owed to
 * an authority — "who set Germany's VAT to 7% on this store" is a question that
 * gets asked, and the answer must exist.
 */
@Service
public class StoreCountryConfigurationService {

    private final StoreDeliveryAdminService delivery;
    private final StoreTaxAdminService tax;
    private final StaffAudit audit;

    StoreCountryConfigurationService(StoreDeliveryAdminService delivery,
                                     StoreTaxAdminService tax, StaffAudit audit) {
        this.delivery = delivery;
        this.tax = tax;
        this.audit = audit;
    }

    @Transactional
    public void setDeliveryAvailability(UUID storeId, String modeCode, String country,
                                        Boolean offered) {
        delivery.setAvailability(storeId, modeCode, country, offered, CurrentStaff.require().email());
        audit.record("STORE_DELIVERY_AVAILABILITY_SET", "STORE", storeId.toString(),
            Map.of("method", modeCode, "country", country.toUpperCase(),
                   "offered", offered == null ? "INHERIT" : offered.toString()));
    }

    @Transactional
    public void replaceDeliveryRates(UUID storeId, String modeCode, String country,
                                     String currency, List<Rung> rungs) {
        delivery.replaceRates(storeId, modeCode, country, currency, rungs);
        Map<String, String> detail = new HashMap<>(Map.of(
            "method", modeCode, "country", country.toUpperCase(),
            "currency", currency.toUpperCase()));
        detail.put("tiers", rungs == null || rungs.isEmpty() ? "removed — store-wide applies"
            : rungs.stream().map(r -> r.minOrderValue().toPlainString() + "→" + r.cost().toPlainString())
                .reduce((a, b) -> a + ", " + b).orElse(""));
        audit.record("STORE_DELIVERY_RATES_REPLACED", "STORE", storeId.toString(), detail);
    }

    @Transactional
    public UUID addTaxRate(UUID storeId, String taxClassCode, String country, String region,
                           BigDecimal ratePercent, BigDecimal minItemValue) {
        UUID id = tax.addRate(storeId, taxClassCode, country, region, ratePercent, minItemValue);
        Map<String, String> detail = new HashMap<>(Map.of(
            "taxClass", taxClassCode, "country", country.toUpperCase(),
            "ratePercent", ratePercent.toPlainString()));
        if (region != null && !region.isBlank()) detail.put("region", region);
        if (minItemValue != null) detail.put("minItemValue", minItemValue.toPlainString());
        audit.record("STORE_TAX_RATE_ADDED", "STORE", storeId.toString(), detail);
        return id;
    }

    @Transactional
    public void removeTaxRate(UUID storeId, UUID rateId) {
        tax.removeRate(storeId, rateId);
        audit.record("STORE_TAX_RATE_REMOVED", "STORE", storeId.toString(),
            Map.of("rateId", rateId.toString()));
    }
}
