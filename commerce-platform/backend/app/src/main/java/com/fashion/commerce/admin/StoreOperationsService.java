package com.fashion.commerce.admin;

import com.fashion.commerce.store.api.StoreAdminService;
import com.fashion.commerce.store.api.StoreAdminService.StoreView;
import com.fashion.commerce.store.api.StoreLocationService;
import com.fashion.commerce.store.api.StoreLocationService.LocationCommand;
import com.fashion.commerce.store.api.StoreLocationService.LocationView;
import com.fashion.commerce.store.api.WebsiteAdminService;
import com.fashion.commerce.store.api.WebsiteAdminService.CreateCommand;
import com.fashion.commerce.store.api.WebsiteAdminService.UpdateCommand;
import com.fashion.commerce.store.api.WebsiteAdminService.WebsitePage;
import com.fashion.commerce.store.api.WebsiteAdminService.WebsiteView;
import com.fashion.commerce.store.api.WebsiteStatus;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Store/Website/StoreLocation writes, audited — the same reason
 * {@link MerchandisingService} exists rather than letting a controller call
 * a module directly: the audit row has to commit in the same transaction as
 * the change it describes. Kept separate from {@code MerchandisingService}
 * because a store is not merchandise; bundling it in there would make that
 * class's name a lie.
 */
@Service
public class StoreOperationsService {

    private final StoreAdminService stores;
    private final WebsiteAdminService websites;
    private final StoreLocationService locations;
    private final StaffAudit audit;

    StoreOperationsService(StoreAdminService stores, WebsiteAdminService websites,
                           StoreLocationService locations, StaffAudit audit) {
        this.stores = stores;
        this.websites = websites;
        this.locations = locations;
        this.audit = audit;
    }

    @Transactional
    public StoreView createStore(String code, String name, String defaultLocale, String defaultCurrency,
                                 String country, String timezone, int returnWindowDays) {
        StoreView created = stores.create(code, name, defaultLocale, defaultCurrency,
            country, timezone, returnWindowDays);
        audit.record("STORE_CREATED", "STORE", code, Map.of("name", name));
        return created;
    }

    @Transactional
    public void updateStore(String code, String name, String country, String timezone,
                            int returnWindowDays, long expectedVersion) {
        stores.update(code, name, country, timezone, returnWindowDays, expectedVersion);
        audit.record("STORE_UPDATED", "STORE", code, Map.of("name", name));
    }

    @Transactional
    public void activateStore(String code) {
        stores.activate(code);
        audit.record("STORE_ACTIVATED", "STORE", code, Map.of());
    }

    @Transactional
    public void deactivateStore(String code) {
        stores.deactivate(code);
        audit.record("STORE_DEACTIVATED", "STORE", code, Map.of());
    }

    @Transactional
    public WebsiteView createWebsite(UUID storeId, CreateCommand command) {
        WebsiteView created = websites.create(storeId, command);
        audit.record("WEBSITE_CREATED", "WEBSITE", created.code(), Map.of("storeId", storeId.toString()));
        return created;
    }

    @Transactional
    public WebsiteView updateWebsite(UUID websiteId, UpdateCommand command) {
        WebsiteView updated = websites.update(websiteId, command);
        audit.record("WEBSITE_UPDATED", "WEBSITE", updated.code(), Map.of());
        return updated;
    }

    @Transactional
    public WebsiteView changeWebsiteStatus(UUID websiteId, WebsiteStatus status) {
        WebsiteView updated = websites.changeStatus(websiteId, status);
        audit.record("WEBSITE_STATUS_CHANGED", "WEBSITE", updated.code(), Map.of("status", status.name()));
        return updated;
    }

    public WebsitePage listWebsites(UUID storeId, int page, int size) {
        return websites.listByStore(storeId, page, size);
    }

    public WebsiteView getWebsite(UUID websiteId) {
        return websites.get(websiteId);
    }

    @Transactional
    public LocationView createLocation(UUID storeId, LocationCommand command) {
        LocationView created = locations.create(storeId, command);
        audit.record("STORE_LOCATION_CREATED", "STORE_LOCATION", created.code(),
            Map.of("storeId", storeId.toString()));
        return created;
    }

    @Transactional
    public LocationView updateLocation(UUID locationId, LocationCommand command) {
        LocationView updated = locations.update(locationId, command);
        audit.record("STORE_LOCATION_UPDATED", "STORE_LOCATION", updated.code(), Map.of());
        return updated;
    }

    @Transactional
    public void deleteLocation(UUID locationId) {
        locations.delete(locationId);
        audit.record("STORE_LOCATION_DELETED", "STORE_LOCATION", locationId.toString(), Map.of());
    }

    @Transactional
    public LocationView setPrimaryLocation(UUID locationId) {
        LocationView updated = locations.setPrimary(locationId);
        audit.record("STORE_LOCATION_PRIMARY_SET", "STORE_LOCATION", updated.code(), Map.of());
        return updated;
    }

    public java.util.List<LocationView> listLocations(UUID storeId) {
        return locations.listByStore(storeId);
    }
}
