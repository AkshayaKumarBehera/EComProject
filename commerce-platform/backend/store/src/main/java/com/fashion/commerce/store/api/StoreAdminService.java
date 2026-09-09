package com.fashion.commerce.store.api;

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
                     String country, String timezone, int returnWindowDays, boolean active,
                     long rowVersion) {}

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
               long expectedVersion);

    void activate(String code);

    /** Never refused — taking a store offline is always allowed. */
    void deactivate(String code);
}
