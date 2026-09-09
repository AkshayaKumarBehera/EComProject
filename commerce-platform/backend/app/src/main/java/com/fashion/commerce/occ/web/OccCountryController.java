package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.IndianRegions;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Countries and their regions. Sections 3.13.1 and 3.13.2.
 *
 * <p>This platform trades in one country, so the shipping and billing lists are
 * the same single entry. That is reported as the store's actual configuration
 * rather than as a longer list filtered down — a client offering a country
 * picker with one option is showing the truth.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/countries")
class OccCountryController {

    private final StoreDirectory stores;

    OccCountryController(StoreDirectory stores) {
        this.stores = stores;
    }

    // ---------------------------------------------------------------- 3.13.1

    @GetMapping
    OccDtos.CountryList countries(@PathVariable String baseSiteId,
                                  @RequestParam(required = false) String type,
                                  @RequestParam(defaultValue = "DEFAULT") String fields) {
        if (type != null && !type.isBlank()
                && !List.of("SHIPPING", "BILLING").contains(type.toUpperCase(Locale.ROOT))) {
            throw BusinessException.badRequest("country.type_unknown",
                "type must be SHIPPING or BILLING");
        }
        String iso = country(requireSite(baseSiteId));
        return new OccDtos.CountryList(List.of(
            new OccDtos.Country(iso, new Locale("", iso).getDisplayCountry())));
    }

    // ---------------------------------------------------------------- 3.13.2

    /** Sorted by name, which is the order a dropdown wants. */
    @GetMapping("/{countryIsoCode}/regions")
    OccDtos.RegionList regions(@PathVariable String baseSiteId,
                               @PathVariable String countryIsoCode,
                               @RequestParam(defaultValue = "DEFAULT") String fields) {
        String iso = country(requireSite(baseSiteId));
        if (!iso.equalsIgnoreCase(countryIsoCode)) {
            // We hold no region table for anywhere else, and an empty list would
            // read as "this country has no states" rather than "not here".
            throw BusinessException.notFound("Country", countryIsoCode);
        }
        return new OccDtos.RegionList(IndianRegions.all().entrySet().stream()
            .map(e -> new OccDtos.Region("IN-" + e.getKey(), e.getKey(), "IN", e.getValue()))
            .sorted(Comparator.comparing(OccDtos.Region::name))
            .toList());
    }

    private String country(UUID storeId) {
        return stores.profile(storeId)
            .map(StoreDirectory.StoreProfile::country)
            .orElse(OccAddressMapper.COUNTRY);
    }

    private UUID requireSite(String baseSiteId) {
        return stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
