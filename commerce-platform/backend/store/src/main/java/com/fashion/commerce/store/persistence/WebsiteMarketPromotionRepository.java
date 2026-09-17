package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarketPromotion;
import com.fashion.commerce.store.domain.WebsiteMarketPromotionId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WebsiteMarketPromotionRepository extends JpaRepository<WebsiteMarketPromotion, WebsiteMarketPromotionId> {

    List<WebsiteMarketPromotion> findByIdWebsiteMarketIdOrderByPriorityDesc(UUID websiteMarketId);

    /** Whether this market overrides the parent set at all. Empty means inherit. */
    boolean existsByIdWebsiteMarketId(UUID websiteMarketId);

    void deleteByIdWebsiteMarketId(UUID websiteMarketId);
}
