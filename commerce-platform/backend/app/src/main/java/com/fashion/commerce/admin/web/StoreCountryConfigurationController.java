package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreCountryConfigurationService;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService.CountryMethod;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService.Rung;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService.StoreCountry;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.tax.api.StoreTaxAdminService;
import com.fashion.commerce.tax.api.StoreTaxAdminService.ClassRates;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shipping methods and tax, configured per country of one Base Store.
 *
 * <p>Under {@code /stores/{storeId}/countries}, so it inherits the store
 * routes' security: reading for the roles that may see a store, writing for
 * those that may administer one.
 */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/countries")
class StoreCountryConfigurationController {

    private final StoreDeliveryAdminService delivery;
    private final StoreTaxAdminService tax;
    private final StoreCountryConfigurationService operations;
    private final RegionDirectory regions;

    StoreCountryConfigurationController(StoreDeliveryAdminService delivery,
                                        StoreTaxAdminService tax,
                                        StoreCountryConfigurationService operations,
                                        RegionDirectory regions) {
        this.delivery = delivery;
        this.tax = tax;
        this.operations = operations;
        this.regions = regions;
    }

    @GetMapping
    List<StoreCountry> countries(@PathVariable UUID storeId) {
        return delivery.countriesFor(storeId);
    }

    /** The states or provinces a regional tax rate can be set for; empty when none. */
    @GetMapping("/{country}/regions")
    List<RegionDirectory.Region> regions(@PathVariable UUID storeId, @PathVariable String country) {
        return regions.regionsOf(country);
    }

    // ---------------------------------------------------------------- shipping

    @GetMapping("/{country}/delivery")
    List<CountryMethod> delivery(@PathVariable UUID storeId, @PathVariable String country,
                                 @RequestParam String currency) {
        return delivery.methodsFor(storeId, country, currency);
    }

    /** @param offered true, false, or null to return to the store-wide setting. */
    record AvailabilityRequest(Boolean offered) {}

    @PutMapping("/{country}/delivery/{modeCode}/availability")
    void availability(@PathVariable UUID storeId, @PathVariable String country,
                      @PathVariable String modeCode, @RequestBody AvailabilityRequest request) {
        operations.setDeliveryAvailability(storeId, modeCode, country, request.offered());
    }

    record RatesRequest(@NotBlank String currency, @NotNull List<Rung> rungs) {}

    /** The whole tier list for this country. An empty list returns it to store-wide. */
    @PutMapping("/{country}/delivery/{modeCode}/rates")
    void rates(@PathVariable UUID storeId, @PathVariable String country,
               @PathVariable String modeCode, @Valid @RequestBody RatesRequest request) {
        operations.replaceDeliveryRates(storeId, modeCode, country, request.currency(),
            request.rungs());
    }

    // --------------------------------------------------------------------- tax

    @GetMapping("/{country}/tax")
    List<ClassRates> tax(@PathVariable UUID storeId, @PathVariable String country) {
        return tax.ratesFor(storeId, country);
    }

    /** @param ratePercent 18 for 18%. */
    record TaxRateRequest(@NotBlank String taxClassCode, String region,
                          @NotNull BigDecimal ratePercent, BigDecimal minItemValue) {}

    @PostMapping("/{country}/tax/rates")
    Map<String, UUID> addRate(@PathVariable UUID storeId, @PathVariable String country,
                              @Valid @RequestBody TaxRateRequest request) {
        return Map.of("id", operations.addTaxRate(storeId, request.taxClassCode(), country,
            request.region(), request.ratePercent(), request.minItemValue()));
    }

    @DeleteMapping("/{country}/tax/rates/{rateId}")
    void removeRate(@PathVariable UUID storeId, @PathVariable String country,
                    @PathVariable UUID rateId) {
        operations.removeTaxRate(storeId, rateId);
    }
}
