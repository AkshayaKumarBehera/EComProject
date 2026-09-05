package com.fashion.commerce.shared.context;

import java.util.Currency;
import java.util.Locale;

/**
 * The multi-brand dimension, resolved once per request and available to every layer.
 *
 * <p>Replaces SAP's {@code baseSiteId} path segment. Because store scoping is
 * pervasive (prices, visibility, promotions, CMS all key on it), threading it
 * manually through call signatures would be both noisy and easy to forget —
 * a forgotten scope is a cross-brand data leak, not a cosmetic bug.
 */
public record StoreContext(String storeCode, Locale locale, Currency currency) {

    public StoreContext {
        if (storeCode == null || storeCode.isBlank()) {
            throw new IllegalArgumentException("storeCode is required");
        }
    }
}
