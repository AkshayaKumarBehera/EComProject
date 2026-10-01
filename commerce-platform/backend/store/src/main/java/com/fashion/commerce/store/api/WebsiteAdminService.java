package com.fashion.commerce.store.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Creates and edits a Website — a customer-facing storefront belonging to a
 * Store. Mirrors {@link StoreAdminService}'s own shape (view record,
 * list/find/create/update, explicit status transitions) with the two things
 * a Website specifically needs that Store doesn't yet: a real multi-state
 * lifecycle (see {@link WebsiteStatus}) and optimistic locking on update,
 * since more than one operator editing the same storefront's domain/SEO/
 * checkout flags concurrently is a real scenario Store's own admin screen
 * never had to face.
 */
public interface WebsiteAdminService {

    record WebsiteView(
        UUID id, UUID storeId, String storeCode, String code, String name, WebsiteStatus status,
        String websiteType, String domain, String baseUrl, String secureUrl,
        String defaultLocale, String defaultCurrency, String country, String region, String timezone,
        String contactEmail, String contactPhone, UUID logoMediaId, UUID faviconMediaId,
        String themeCode, String seoTitle, String seoDescription,
        boolean checkoutEnabled, boolean guestCheckoutEnabled, boolean customerRegistrationEnabled,
        UUID channelId,
        long rowVersion, Instant createdAt, Instant updatedAt) {}

    record CreateCommand(
        String code, String name, String websiteType, String domain, String baseUrl, String secureUrl,
        String defaultLocale, String defaultCurrency, String country, String region, String timezone,
        String contactEmail, String contactPhone, UUID logoMediaId, UUID faviconMediaId,
        String themeCode, String seoTitle, String seoDescription,
        boolean checkoutEnabled, boolean guestCheckoutEnabled, boolean customerRegistrationEnabled) {}

    /** Identical fields to {@link CreateCommand} plus the version this edit was based on. */
    record UpdateCommand(
        long expectedVersion, String name, String websiteType, String domain, String baseUrl,
        String secureUrl, String defaultLocale, String defaultCurrency, String country, String region,
        String timezone, String contactEmail, String contactPhone, UUID logoMediaId, UUID faviconMediaId,
        String themeCode, String seoTitle, String seoDescription,
        boolean checkoutEnabled, boolean guestCheckoutEnabled, boolean customerRegistrationEnabled) {}

    record WebsitePage(java.util.List<WebsiteView> items, long totalCount, int page, int size) {}

    WebsitePage listByStore(UUID storeId, int page, int size);

    WebsiteView get(UUID websiteId);

    WebsiteView create(UUID storeId, CreateCommand command);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code website.conflict}) if {@code expectedVersion} does not
     *         match the row's current version — the same reload-and-reapply
     *         shape {@code MediaConfigurationService.update} already uses.
     */
    WebsiteView update(UUID websiteId, UpdateCommand command);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 422 if
     *         activating and the Website is missing a domain, base URL,
     *         default locale, or default currency — the Phase-1 subset of
     *         the spec's full activation checklist; the rest (payment/
     *         delivery/tax/inventory/content/SEO completeness) is deferred
     *         to the phase that introduces each relationship.
     */
    WebsiteView changeStatus(UUID websiteId, WebsiteStatus status);

    /**
     * Points this website at the channel it serves.
     *
     * <p>A relationship edit rather than a field on the create and update
     * commands: it carries no {@code expectedVersion}, because assigning a
     * channel does not conflict with someone else renaming the site.
     *
     * <p>{@code null} clears it. The channel must belong to this website's own
     * store — a website cannot serve a channel its store does not operate.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 422 when the
     *         channel belongs to a different store
     */
    WebsiteView assignChannel(UUID websiteId, UUID channelId);
}
