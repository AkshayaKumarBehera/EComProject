package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarket;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebsiteMarketRepository extends JpaRepository<WebsiteMarket, UUID> {
    List<WebsiteMarket> findByWebsiteIdOrderByCreatedAtAsc(UUID websiteId);
    Optional<WebsiteMarket> findByWebsiteIdAndMarketId(UUID websiteId, UUID marketId);
    Optional<WebsiteMarket> findByWebsiteIdAndPrimaryTrue(UUID websiteId);
    boolean existsByWebsiteIdAndMarketId(UUID websiteId, UUID marketId);
    long countByMarketId(UUID marketId);
    long countByMarketIdAndStatus(UUID marketId, WebsiteMarketStatus status);
}
