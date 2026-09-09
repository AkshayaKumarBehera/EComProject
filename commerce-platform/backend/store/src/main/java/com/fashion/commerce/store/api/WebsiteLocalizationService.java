package com.fashion.commerce.store.api;

import java.util.List;
import java.util.UUID;

/**
 * Manages which languages and currencies a Website offers — {@code
 * website_language}/{@code website_currency} (V24), the same join-table shape
 * as {@code store_locale}/{@code store_currency} one level up. Read and write
 * live together here, unlike {@link StoreDirectory} (deliberately read-only,
 * since Store's own language/currency assignment has no admin write path
 * yet) — a Website's set changes often enough through this feature that
 * splitting reads and writes into two services would only add indirection.
 */
public interface WebsiteLocalizationService {

    record LanguageAssignment(String locale, boolean enabled, boolean isDefault) {}

    record CurrencyAssignment(String currency, boolean enabled, boolean isDefault) {}

    List<LanguageAssignment> languages(UUID websiteId);

    /** Idempotent: adding a locale already assigned just returns the existing row. */
    void addLanguage(UUID websiteId, String locale);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 422 if
     *         {@code locale} is the website's current default — a website
     *         must always have a default language among its assigned ones.
     */
    void removeLanguage(UUID websiteId, String locale);

    /** Assigns the locale first if it isn't already, then makes it the default. */
    void setDefaultLanguage(UUID websiteId, String locale);

    void setLanguageEnabled(UUID websiteId, String locale, boolean enabled);

    List<CurrencyAssignment> currencies(UUID websiteId);

    void addCurrency(UUID websiteId, String currency);

    void removeCurrency(UUID websiteId, String currency);

    void setDefaultCurrency(UUID websiteId, String currency);

    void setCurrencyEnabled(UUID websiteId, String currency, boolean enabled);
}
