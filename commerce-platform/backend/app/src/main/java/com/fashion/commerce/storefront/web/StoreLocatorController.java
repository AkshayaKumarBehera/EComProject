package com.fashion.commerce.storefront.web;

import com.fashion.commerce.store.api.StoreLocationService;
import com.fashion.commerce.store.api.StoreLocationService.LocationView;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public, unauthenticated read for the Store Locator page — the header/
 * footer link every storefront page already carries
 * ({@code href="/stores"}), previously dead: no such route existed. Lives
 * under {@code /storefront/**} (permitAll in SecurityConfig, "browsing and
 * the whole guest path stay open") rather than the OCC surface, which
 * requires a {@code SCOPE_basic} token — a store locator is exactly the
 * kind of page a shopper should see before ever obtaining one.
 */
@RestController
@RequestMapping("/storefront/v1/store-locations")
class StoreLocatorController {

    private final StoreLocationService locations;

    StoreLocatorController(StoreLocationService locations) {
        this.locations = locations;
    }

    @GetMapping
    List<LocationView> list(@RequestParam(required = false) String country) {
        return locations.activeLocations(country);
    }
}
