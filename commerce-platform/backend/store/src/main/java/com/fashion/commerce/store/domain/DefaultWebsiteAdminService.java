package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteAdminService;
import com.fashion.commerce.store.api.WebsiteStatus;
import com.fashion.commerce.store.persistence.StoreRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultWebsiteAdminService implements WebsiteAdminService {

    private final WebsiteRepository websites;
    private final StoreRepository stores;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    DefaultWebsiteAdminService(WebsiteRepository websites, StoreRepository stores,
                               org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.websites = websites;
        this.stores = stores;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public WebsitePage listByStore(UUID storeId, int page, int size) {
        var result = websites.findByStoreId(storeId, PageRequest.of(page, size, Sort.by("code")));
        Store store = requireStore(storeId);
        List<WebsiteView> items = result.getContent().stream().map(w -> toView(w, store)).toList();
        return new WebsitePage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public WebsiteView get(UUID websiteId) {
        Website website = require(websiteId);
        return toView(website, requireStore(website.getStoreId()));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public WebsiteView create(UUID storeId, CreateCommand command) {
        Store store = requireStore(storeId);
        if (websites.existsByCode(command.code())) {
            throw BusinessException.conflict("website.code_exists",
                "A website with code " + command.code() + " already exists");
        }
        if (websites.existsByDomain(command.domain())) {
            throw BusinessException.conflict("website.domain_exists",
                "A website with domain " + command.domain() + " already exists");
        }
        Website website = new Website(storeId, command.code(), command.name(), command.domain(),
            command.baseUrl(), command.defaultLocale(), command.defaultCurrency(), command.country());
        applyOptionalFields(website, command.websiteType(), command.secureUrl(), command.region(),
            command.timezone(), command.contactEmail(), command.contactPhone(), command.logoMediaId(),
            command.faviconMediaId(), command.themeCode(), command.seoTitle(),
            command.seoDescription(),
            command.checkoutEnabled(), command.guestCheckoutEnabled(), command.customerRegistrationEnabled());
        return toView(websites.save(website), store);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public WebsiteView update(UUID websiteId, UpdateCommand command) {
        Website website = require(websiteId);
        if (website.getRowVersion() != command.expectedVersion()) {
            throw BusinessException.conflict("website.conflict",
                "This website was changed by someone else — reload and reapply your changes");
        }
        if (!website.getDomain().equals(command.domain()) && websites.existsByDomain(command.domain())) {
            throw BusinessException.conflict("website.domain_exists",
                "A website with domain " + command.domain() + " already exists");
        }
        website.rename(command.name());
        website.setDomain(command.domain());
        website.setBaseUrl(command.baseUrl());
        website.setDefaultLocale(command.defaultLocale());
        website.setDefaultCurrency(command.defaultCurrency());
        website.setCountry(command.country());
        applyOptionalFields(website, command.websiteType(), command.secureUrl(), command.region(),
            command.timezone(), command.contactEmail(), command.contactPhone(), command.logoMediaId(),
            command.faviconMediaId(), command.themeCode(), command.seoTitle(),
            command.seoDescription(),
            command.checkoutEnabled(), command.guestCheckoutEnabled(), command.customerRegistrationEnabled());
        return toView(website, requireStore(website.getStoreId()));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public WebsiteView changeStatus(UUID websiteId, WebsiteStatus status) {
        Website website = require(websiteId);
        if (status == WebsiteStatus.ACTIVE) {
            validateActivation(website);
        }
        website.changeStatus(status);
        return toView(website, requireStore(website.getStoreId()));
    }

    /**
     * Phase-1 subset of the spec's full activation checklist — domain and
     * regional defaults only. Payment/delivery/tax/inventory/content/SEO
     * completeness checks are deferred to the phase that introduces each of
     * those relationships; validating a relationship's completeness before
     * the relationship itself exists would only ever pass trivially.
     */
    private void validateActivation(Website website) {
        List<String> errors = new java.util.ArrayList<>();
        if (website.getDomain() == null || website.getDomain().isBlank()) {
            errors.add("Domain is required to activate a website");
        }
        if (website.getBaseUrl() == null || website.getBaseUrl().isBlank()) {
            errors.add("Base URL is required to activate a website");
        }
        if (website.getDefaultLocale() == null || website.getDefaultLocale().isBlank()) {
            errors.add("A default language is required to activate a website");
        }
        if (website.getDefaultCurrency() == null || website.getDefaultCurrency().isBlank()) {
            errors.add("A default currency is required to activate a website");
        }
        if (!errors.isEmpty()) {
            throw BusinessException.unprocessable("website.activation_incomplete", String.join("; ", errors));
        }
    }

    private void applyOptionalFields(Website website, String websiteType, String secureUrl, String region,
                                     String timezone, String contactEmail, String contactPhone,
                                     UUID logoMediaId, UUID faviconMediaId, String themeCode,
                                     String seoTitle,
                                     String seoDescription, boolean checkoutEnabled,
                                     boolean guestCheckoutEnabled, boolean customerRegistrationEnabled) {
        website.setWebsiteType(websiteType);
        website.setSecureUrl(secureUrl);
        website.setRegion(region);
        if (timezone != null && !timezone.isBlank()) website.setTimezone(timezone);
        website.setContactEmail(contactEmail);
        website.setContactPhone(contactPhone);
        website.setLogoMediaId(logoMediaId);
        website.setFaviconMediaId(faviconMediaId);
        // Blank is the operator clearing the field, which means inherit — not a
        // website themed with the empty string.
        website.setThemeCode(themeCode == null || themeCode.isBlank() ? null : themeCode.trim());
        website.setSeoTitle(seoTitle);
        website.setSeoDescription(seoDescription);
        website.setCheckoutEnabled(checkoutEnabled);
        website.setGuestCheckoutEnabled(guestCheckoutEnabled);
        website.setCustomerRegistrationEnabled(customerRegistrationEnabled);
    }

    private Website require(UUID websiteId) {
        return websites.findById(websiteId)
            .orElseThrow(() -> BusinessException.notFound("Website", websiteId.toString()));
    }

    private Store requireStore(UUID storeId) {
        return stores.findById(storeId)
            .orElseThrow(() -> BusinessException.notFound("Store", storeId.toString()));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public WebsiteView assignChannel(UUID websiteId, UUID channelId) {
        Website website = require(websiteId);
        if (channelId != null) {
            // The channel must belong to this website's own store. Without this a
            // website could serve a channel another store operates, and every
            // order placed through it would be attributed to a channel its store
            // never ran.
            Long owned = jdbc.queryForObject(
                "SELECT count(*) FROM store_channel WHERE id = ? AND store_id = ?",
                Long.class, channelId, website.getStoreId());
            if (owned == null || owned == 0) {
                throw BusinessException.unprocessable("website.channel_not_in_store",
                    "That channel belongs to a different store");
            }
        }
        website.setChannelId(channelId);
        return toView(website, requireStore(website.getStoreId()));
    }

    private WebsiteView toView(Website w, Store store) {
        return new WebsiteView(w.getId(), w.getStoreId(), store.getCode(), w.getCode(), w.getName(),
            w.getStatus(), w.getWebsiteType(), w.getDomain(), w.getBaseUrl(), w.getSecureUrl(),
            w.getDefaultLocale(), w.getDefaultCurrency(), w.getCountry(), w.getRegion(), w.getTimezone(),
            w.getContactEmail(), w.getContactPhone(), w.getLogoMediaId(), w.getFaviconMediaId(),
            w.getThemeCode(), w.getSeoTitle(), w.getSeoDescription(), w.isCheckoutEnabled(), w.isGuestCheckoutEnabled(),
            w.isCustomerRegistrationEnabled(), w.getChannelId(),
            w.getRowVersion(), w.getCreatedAt(), w.getUpdatedAt());
    }
}
