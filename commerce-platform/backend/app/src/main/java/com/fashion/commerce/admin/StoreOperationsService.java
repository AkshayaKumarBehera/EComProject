package com.fashion.commerce.admin;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.WebsiteProductPublishingService;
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
import com.fashion.commerce.store.api.WebsiteDomainService;
import com.fashion.commerce.store.api.WebsiteDomainService.DomainView;
import com.fashion.commerce.store.api.WebsiteLocalizationService;
import com.fashion.commerce.store.api.WebsiteLocalizationService.CurrencyAssignment;
import com.fashion.commerce.store.api.WebsiteLocalizationService.LanguageAssignment;
import com.fashion.commerce.store.api.WebsiteStatus;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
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
    private final WebsiteDomainService domains;
    private final WebsiteLocalizationService localization;
    private final WebsiteProductPublishingService websiteCatalog;
    private final ProductQueryService products;
    private final StaffAudit audit;

    StoreOperationsService(StoreAdminService stores, WebsiteAdminService websites,
                           StoreLocationService locations, WebsiteDomainService domains,
                           WebsiteLocalizationService localization,
                           WebsiteProductPublishingService websiteCatalog,
                           ProductQueryService products, StaffAudit audit) {
        this.stores = stores;
        this.websites = websites;
        this.locations = locations;
        this.domains = domains;
        this.localization = localization;
        this.websiteCatalog = websiteCatalog;
        this.products = products;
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
        // The website's own `domain` column (V24) is the scalar this write already
        // set; website_domain (V25) is the real one-to-many underneath it, and a
        // newly created website needs its first row there too, or its only domain
        // would be invisible to the domain-management screen that lists this table.
        domains.add(created.id(), created.domain());
        audit.record("WEBSITE_CREATED", "WEBSITE", created.code(), Map.of("storeId", storeId.toString()));
        return created;
    }

    @Transactional
    public WebsiteView updateWebsite(UUID websiteId, UpdateCommand command) {
        WebsiteView updated = websites.update(websiteId, command);
        syncPrimaryDomain(websiteId, updated.domain());
        audit.record("WEBSITE_UPDATED", "WEBSITE", updated.code(), Map.of());
        return updated;
    }

    /**
     * The General tab's own {@code domain} field (Phase 1) still writes
     * straight to {@code website.domain}; this keeps the Phase-2
     * {@code website_domain} table's primary row in step with it, so the two
     * models of "this website's domain" never disagree about which one it is.
     */
    private void syncPrimaryDomain(UUID websiteId, String domain) {
        List<DomainView> existing = domains.list(websiteId);
        if (existing.stream().anyMatch(d -> d.primary() && d.domain().equals(domain))) {
            return;
        }
        DomainView entry = existing.stream()
            .filter(d -> d.domain().equals(domain))
            .findFirst()
            .orElseGet(() -> domains.add(websiteId, domain));
        domains.setPrimary(websiteId, entry.id());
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

    // ------------------------------------------------------------ domains

    public List<DomainView> listDomains(UUID websiteId) {
        return domains.list(websiteId);
    }

    @Transactional
    public DomainView addDomain(UUID websiteId, String domain) {
        DomainView created = domains.add(websiteId, domain);
        audit.record("WEBSITE_DOMAIN_ADDED", "WEBSITE", websiteId.toString(), Map.of("domain", domain));
        return created;
    }

    @Transactional
    public void removeDomain(UUID websiteId, UUID domainId) {
        domains.remove(websiteId, domainId);
        audit.record("WEBSITE_DOMAIN_REMOVED", "WEBSITE", websiteId.toString(),
            Map.of("domainId", domainId.toString()));
    }

    @Transactional
    public DomainView setPrimaryDomain(UUID websiteId, UUID domainId) {
        DomainView updated = domains.setPrimary(websiteId, domainId);
        audit.record("WEBSITE_DOMAIN_PRIMARY_SET", "WEBSITE", websiteId.toString(),
            Map.of("domain", updated.domain()));
        return updated;
    }

    @Transactional
    public DomainView verifyDomain(UUID websiteId, UUID domainId) {
        DomainView updated = domains.verify(websiteId, domainId);
        audit.record("WEBSITE_DOMAIN_VERIFIED", "WEBSITE", websiteId.toString(),
            Map.of("domain", updated.domain()));
        return updated;
    }

    // --------------------------------------------------- languages/currencies

    public List<LanguageAssignment> listLanguages(UUID websiteId) {
        return localization.languages(websiteId);
    }

    @Transactional
    public void addLanguage(UUID websiteId, String locale) {
        localization.addLanguage(websiteId, locale);
        audit.record("WEBSITE_LANGUAGE_ADDED", "WEBSITE", websiteId.toString(), Map.of("locale", locale));
    }

    @Transactional
    public void removeLanguage(UUID websiteId, String locale) {
        localization.removeLanguage(websiteId, locale);
        audit.record("WEBSITE_LANGUAGE_REMOVED", "WEBSITE", websiteId.toString(), Map.of("locale", locale));
    }

    @Transactional
    public void setDefaultLanguage(UUID websiteId, String locale) {
        localization.setDefaultLanguage(websiteId, locale);
        audit.record("WEBSITE_LANGUAGE_DEFAULT_SET", "WEBSITE", websiteId.toString(), Map.of("locale", locale));
    }

    @Transactional
    public void setLanguageEnabled(UUID websiteId, String locale, boolean enabled) {
        localization.setLanguageEnabled(websiteId, locale, enabled);
        audit.record("WEBSITE_LANGUAGE_ENABLED_SET", "WEBSITE", websiteId.toString(),
            Map.of("locale", locale, "enabled", String.valueOf(enabled)));
    }

    public List<CurrencyAssignment> listCurrencies(UUID websiteId) {
        return localization.currencies(websiteId);
    }

    @Transactional
    public void addCurrency(UUID websiteId, String currency) {
        localization.addCurrency(websiteId, currency);
        audit.record("WEBSITE_CURRENCY_ADDED", "WEBSITE", websiteId.toString(), Map.of("currency", currency));
    }

    @Transactional
    public void removeCurrency(UUID websiteId, String currency) {
        localization.removeCurrency(websiteId, currency);
        audit.record("WEBSITE_CURRENCY_REMOVED", "WEBSITE", websiteId.toString(), Map.of("currency", currency));
    }

    @Transactional
    public void setDefaultCurrency(UUID websiteId, String currency) {
        localization.setDefaultCurrency(websiteId, currency);
        audit.record("WEBSITE_CURRENCY_DEFAULT_SET", "WEBSITE", websiteId.toString(), Map.of("currency", currency));
    }

    @Transactional
    public void setCurrencyEnabled(UUID websiteId, String currency, boolean enabled) {
        localization.setCurrencyEnabled(websiteId, currency, enabled);
        audit.record("WEBSITE_CURRENCY_ENABLED_SET", "WEBSITE", websiteId.toString(),
            Map.of("currency", currency, "enabled", String.valueOf(enabled)));
    }

    // ---------------------------------------------------------- catalog

    public ProductQueryService.AdminPublicationPage listWebsiteCatalog(UUID websiteId, int page, int size, String q) {
        return products.publicationsInWebsite(websiteId, page, size, q);
    }

    @Transactional
    public void publishToWebsite(UUID websiteId, String productCode) {
        websiteCatalog.publish(productCode, websiteId);
        audit.record("WEBSITE_PRODUCT_PUBLISHED", "WEBSITE", websiteId.toString(),
            Map.of("productCode", productCode));
    }

    @Transactional
    public void unpublishFromWebsite(UUID websiteId, String productCode) {
        websiteCatalog.unpublish(productCode, websiteId);
        audit.record("WEBSITE_PRODUCT_UNPUBLISHED", "WEBSITE", websiteId.toString(),
            Map.of("productCode", productCode));
    }
}
