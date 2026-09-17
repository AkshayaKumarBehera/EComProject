package com.fashion.commerce.store.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Manages one Website's assignment/configuration of reusable Markets. */
public interface WebsiteMarketAdminService {

    record WebsiteMarketView(UUID id, UUID websiteId, UUID marketId, String marketCode,
                             String marketName, WebsiteMarketStatus status, boolean isDefault,
                             String defaultCurrency, String defaultLanguage,
                             long rowVersion, Instant createdAt, Instant updatedAt) {}

    record Configuration(String defaultCurrency, String defaultLanguage, long expectedVersion) {}

    List<WebsiteMarketView> list(UUID websiteId);
    Optional<WebsiteMarketView> find(UUID websiteId, UUID websiteMarketId);
    WebsiteMarketView assign(UUID websiteId, UUID marketId);
    WebsiteMarketView configure(UUID websiteId, UUID websiteMarketId, Configuration configuration);
    WebsiteMarketView changeStatus(UUID websiteId, UUID websiteMarketId, WebsiteMarketStatus status);
    WebsiteMarketView setDefault(UUID websiteId, UUID websiteMarketId);
    void remove(UUID websiteId, UUID websiteMarketId);
}
