package com.fashion.commerce.store.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

/**
 * Creates and edits a store. {@link StoreDirectory} stays the one every
 * request-serving module reads through; this is the write path an admin
 * screen uses, and nothing else should call it — a store's locale and
 * currency are load-bearing for every price row and cart that already
 * assumes them, which is why {@link #update} cannot touch either.
 */
public interface StoreAdminService {

    /** India-GST tax display/estimation policy — see V19's own migration note on what this platform's tax model is. */
    record TaxConfiguration(boolean netPricing, boolean externalTaxEnabled, boolean taxEstimationEnabled) {}

    /**
     * Checkout and fulfilment policy — a typed section, not a key-value
     * blob, matching every other typed group this API already exposes.
     * {@code pickupInStoreMode} is one of {@code DISABLED}/{@code ENABLED}/
     * {@code DISPLAY_ONLY} (see V19's own column comment).
     */
    record CheckoutConfiguration(String orderProcessCode, String returnProcessCode, boolean codEnabled,
                                 BigDecimal codSurcharge, BigDecimal codMaxOrderValue,
                                 boolean customerAllowedToIgnoreSuggestions, boolean captchaCheckEnabled,
                                 boolean expressCheckoutEnabled, String checkoutFlowGroup,
                                 String pickupInStoreMode, boolean requestedRetrievalDateEnabled) {}

    record StoreView(UUID id, String code, String name, String defaultLocale, String defaultCurrency,
                     String country, String timezone, int returnWindowDays, StoreStatus status, boolean active,
                     String themeCode, String urlPath, boolean defaultSite,
                     long websiteCount, Instant createdAt, Instant updatedAt,
                     TaxConfiguration taxConfiguration, CheckoutConfiguration configuration,
                     long rowVersion) {}

    record StorePage(List<StoreView> data, PageMetadata page) {}
    record PageMetadata(int number, int size, long totalElements, int totalPages) {}

    StorePage search(String query, StoreStatus status, String country,
                     int page, int size, String sort, String direction);

    List<StoreView> listAll();

    Optional<StoreView> find(String code);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    StoreView create(String code, String name, String defaultLocale, String defaultCurrency,
                     String country, String timezone, int returnWindowDays);

    /**
     * Locale and currency are set once at creation — see the type's own note.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code store.conflict}) if {@code expectedVersion} does not
     *         match the row's current version — the same reload-and-reapply
     *         shape {@code MediaConfigurationService.update} already uses.
     */
    void update(String code, String name, String country, String timezone, int returnWindowDays,
                String themeCode, String urlPath,
               long expectedVersion);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code store.conflict}) on a stale {@code expectedVersion} —
     *         the same reload-and-reapply shape {@link #update} already uses.
     */
    StoreView updateTaxConfiguration(String code, TaxConfiguration config, long expectedVersion);

    StoreView updateConfiguration(String code, CheckoutConfiguration config, long expectedVersion);

    void activate(String code);

    /** Never refused — taking a store offline is always allowed. */
    void deactivate(String code);

    StoreView changeStatus(String code, StoreStatus status);

    StoreView duplicate(String code, String newCode, String newName);

    void delete(String code);
}
