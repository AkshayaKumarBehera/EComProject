package com.fashion.commerce.store.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A store's physical/operational locations — address, geo, hours, contact —
 * as distinct from {@code warehouse} (stock/fulfillment; see the entity's
 * own javadoc). Backs both the Backoffice's Locations tab and the
 * storefront's public Store Locator page.
 */
public interface StoreLocationService {

    record LocationView(UUID id, UUID storeId, String code, String name,
                        String addressLine1, String addressLine2, String city, String region,
                        String postalCode, String country, String contactName, String contactEmail,
                        String contactPhone, BigDecimal latitude, BigDecimal longitude, String timezone,
                        String locationType, boolean active, boolean primary,
                        long rowVersion, Instant createdAt, Instant updatedAt) {}

    record LocationCommand(String code, String name, String addressLine1, String addressLine2,
                           String city, String region, String postalCode, String country,
                           String contactName, String contactEmail, String contactPhone,
                           BigDecimal latitude, BigDecimal longitude, String timezone, String locationType) {}

    List<LocationView> listByStore(UUID storeId);

    LocationView create(UUID storeId, LocationCommand command);

    LocationView update(UUID locationId, LocationCommand command);

    void delete(UUID locationId);

    /** Demotes every sibling location for the same store — exclusive per store, like Media's set-primary. */
    LocationView setPrimary(UUID locationId);

    /** Public, unauthenticated read for the storefront's Store Locator — active locations only. */
    List<LocationView> activeLocations(String country);
}
