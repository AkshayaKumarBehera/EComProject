package com.fashion.commerce.occ.web;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.api.StockLocation;
import com.fashion.commerce.occ.OccProductMapper;
import com.fashion.commerce.sales.api.CheckoutOptionsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Site and store configuration, as an OCC client discovers it.
 *
 * <p>SAP splits this between a BaseSite and a BaseStore so several sites can
 * share commercial configuration. This platform has one storefront per market,
 * each with its own legal entity, GST registration and settlement account, so
 * the two always move together and are one row. The split is reproduced on the
 * wire because clients read it, not because it means anything here — every site
 * returns exactly one store, and that store's name is the site's own uid.
 */
@RestController
class OccBaseSiteController {

    private final StoreDirectory stores;
    private final CheckoutOptionsService checkout;
    private final InventoryService inventory;

    OccBaseSiteController(StoreDirectory stores, CheckoutOptionsService checkout,
                          InventoryService inventory) {
        this.stores = stores;
        this.checkout = checkout;
        this.inventory = inventory;
    }

    /**
     * Every site, with its store in FULL detail as the contract specifies.
     *
     * <p>Not under a {@code baseSiteId}, because this is how a client learns
     * which site identifiers exist in the first place.
     */
    @GetMapping("/occ/v2/basesites")
    OccDtos.BaseSiteList baseSites(@RequestParam(defaultValue = "DEFAULT") String fields) {
        return new OccDtos.BaseSiteList(stores.activeStoreIds().stream()
            .map(stores::profile)
            .flatMap(Optional::stream)
            .map(profile -> baseSite(profile, fields))
            .toList());
    }

    @GetMapping("/occ/v2/{baseSiteId}/basestores/{baseStoreUid}")
    OccDtos.BaseStore baseStore(@PathVariable String baseSiteId,
                                @PathVariable String baseStoreUid,
                                @RequestParam(defaultValue = "DEFAULT") String fields) {
        StoreDirectory.StoreProfile profile = stores.idForCode(baseSiteId)
            .flatMap(stores::profile)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));

        // The store belongs to the site. Serving a different site's store because
        // the uid happened to match would let a caller read one market's payment
        // provider and collection points through another market's URL.
        if (!profile.code().equalsIgnoreCase(baseStoreUid)) {
            throw BusinessException.notFound("BaseStore", baseStoreUid);
        }
        return baseStore(profile, fields);
    }

    // ----------------------------------------------------------------- detail

    private OccDtos.BaseSite baseSite(StoreDirectory.StoreProfile profile, String fields) {
        boolean basic = "BASIC".equalsIgnoreCase(fields);

        // The contract says base sites come back with their stores in FULL mode,
        // so the store is included unless the caller explicitly asked for less.
        List<OccDtos.BaseStore> attached = basic ? List.of()
            : List.of(baseStore(profile, "FULL"));

        Map<String, String> settings = new LinkedHashMap<>();
        if (profile.marketCode() != null) settings.put("market", profile.marketCode());
        if (profile.timezone() != null) settings.put("timezone", profile.timezone());
        // Whether prices are stored net or gross changes what every figure on the
        // site means, so a client configuring itself should be told.
        settings.put("netPricing", String.valueOf(profile.netPricing()));

        return new OccDtos.BaseSite(profile.code(), profile.name(), attached,
            null,                                   // themes are a storefront concern
            language(profile.defaultLocale(), profile),
            profile.defaultLocale(),
            "B2C",
            // This storefront encodes the market in the path rather than the
            // language and currency, so the OOTB list would be a lie.
            List.of(), List.of(),
            Boolean.FALSE, Boolean.TRUE,
            // Browsing needs no login. That is a storefront decision, and a
            // client that hides the catalogue behind a sign-in because of this
            // flag would be wrong about this site.
            Boolean.FALSE,
            settings);
    }

    private OccDtos.BaseStore baseStore(StoreDirectory.StoreProfile profile, String fields) {
        boolean basic = "BASIC".equalsIgnoreCase(fields);

        List<OccDtos.Currency> currencies = profile.currencies().stream()
            .map(c -> new OccDtos.Currency(c.isocode(), c.name(), c.symbol(), c.active()))
            .toList();
        List<OccDtos.Language> languages = profile.locales().stream()
            .map(l -> new OccDtos.Language(l.isocode(), l.name(), l.nativeName(), l.active()))
            .toList();

        List<StockLocation> pickup = basic ? List.of()
            : inventory.collectionPointsIn(profile.id());

        OccDtos.DeliveryModeList modes = basic ? null : new OccDtos.DeliveryModeList(
            checkout.deliveryModesFor(profile.id()).stream()
                .map(m -> new OccDtos.DeliveryMode(m.code(), m.name(), m.description(),
                    new OccDtos.Price(m.currency(), m.fromCost(), "BUY",
                        OccProductMapper.formatted(m.fromCost()), 1L, null)))
                .toList());

        return new OccDtos.BaseStore(profile.code(),
            // GST is computed in this platform, not by an external tax engine.
            Boolean.FALSE,
            profile.paymentGateway(),
            null,                                   // no distinct return process code
            null,                                   // no configured search radius
            profile.orderProcessCode(),
            currencies,
            currencies.stream()
                .filter(c -> c.isocode().equals(profile.defaultCurrency()))
                .findFirst().orElse(null),
            // The origin a parcel leaves from is decided per order by sourcing,
            // not fixed on the store, so there is no honest single answer.
            null,
            language(profile.defaultLocale(), profile),
            profile.country() == null ? List.of()
                : List.of(new OccDtos.Country(profile.country(),
                    new Locale("", profile.country()).getDisplayCountry())),
            modes,
            languages,
            pickup.stream().map(this::pointOfService).toList(),
            Boolean.FALSE);
    }

    private OccDtos.Language language(String code, StoreDirectory.StoreProfile profile) {
        return profile.locales().stream()
            .filter(l -> l.isocode().equals(code)).findFirst()
            .map(l -> new OccDtos.Language(l.isocode(), l.name(), l.nativeName(), l.active()))
            .orElse(code == null ? null : new OccDtos.Language(code, code, code, true));
    }

    private OccDtos.PointOfService pointOfService(StockLocation at) {
        return new OccDtos.PointOfService(at.code(), at.displayName(),
            new OccDtos.Address(null, null, null, null, null, null,
                at.line1(), at.line2(), at.city(), null, null, at.postalCode(),
                at.phone(), null, null,
                new OccDtos.Country(at.country(), at.country() == null ? null
                    : new Locale("", at.country()).getDisplayCountry()),
                null, null, null, null),
            at.latitude() == null ? null : new OccDtos.GeoPoint(at.latitude(), at.longitude()),
            null, null,
            // Stock is meaningless without a product; a caller asking where the
            // shops are has not named one.
            null);
    }
}
