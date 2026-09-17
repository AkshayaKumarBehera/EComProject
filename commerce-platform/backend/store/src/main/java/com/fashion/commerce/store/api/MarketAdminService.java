package com.fashion.commerce.store.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Application boundary for reusable Market definitions and their countries. */
public interface MarketAdminService {

    record MarketView(UUID id, String code, String name, MarketStatus status,
                      String defaultCountry, String defaultCurrency, String defaultLanguage,
                      String timezone, List<CountryView> countries,
                      long rowVersion, Instant createdAt, Instant updatedAt) {}

    record CountryView(String countryCode, boolean isDefault) {}

    record MarketCommand(String name, String defaultCountry, String defaultCurrency,
                         String defaultLanguage, String timezone, long expectedVersion) {}

    List<MarketView> list();
    Optional<MarketView> find(UUID marketId);
    Optional<MarketView> findByCode(String code);
    MarketView create(String code, MarketCommand command);
    MarketView update(UUID marketId, MarketCommand command);
    MarketView changeStatus(UUID marketId, MarketStatus status);
    MarketView addCountry(UUID marketId, String countryCode, boolean isDefault);
    MarketView setDefaultCountry(UUID marketId, String countryCode);
    MarketView removeCountry(UUID marketId, String countryCode);
}
