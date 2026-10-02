package com.fashion.commerce.storefront.web;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.shared.geo.RegionDirectory.Region;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * The states, provinces or emirates an address form offers for a country.
 *
 * <p>Public: a guest fills in an address before signing in, if ever. An empty
 * list means the country has no regions and the form takes none — or, for a
 * country such as the UK, an optional free-text county.
 */
@RestController
@RequestMapping("/storefront/v1/countries/{country}/regions")
class RegionController {

    private final RegionDirectory regions;

    RegionController(RegionDirectory regions) { this.regions = regions; }

    @GetMapping
    List<Region> regions(@PathVariable String country) {
        if (!country.matches("^[A-Za-z]{2}$")) {
            throw BusinessException.badRequest("region.invalid_country",
                "'%s' is not a two-letter country code".formatted(country));
        }
        return regions.regionsOf(country);
    }
}
