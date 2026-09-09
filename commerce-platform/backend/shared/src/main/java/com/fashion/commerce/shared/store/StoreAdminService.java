package com.fashion.commerce.shared.store;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Creates and edits a store. {@link StoreDirectory} stays the one every
 * request-serving module reads through; this is the write path an admin
 * screen uses, and nothing else should call it — a store's locale and
 * currency are load-bearing for every price row and cart that already
 * assumes them, which is why {@link #update} cannot touch either.
 */
public interface StoreAdminService {

    record StoreView(UUID id, String code, String name, String defaultLocale, String defaultCurrency,
                     String country, String timezone, int returnWindowDays, boolean active) {}

    List<StoreView> listAll();

    Optional<StoreView> find(String code);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    StoreView create(String code, String name, String defaultLocale, String defaultCurrency,
                     String country, String timezone, int returnWindowDays);

    /** Locale and currency are set once at creation — see the type's own note. */
    void update(String code, String name, String country, String timezone, int returnWindowDays);

    void activate(String code);

    /** Never refused — taking a store offline is always allowed. */
    void deactivate(String code);
}
