package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarketDeliveryMethod;
import com.fashion.commerce.store.domain.WebsiteMarketDeliveryMethodId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WebsiteMarketDeliveryMethodRepository extends JpaRepository<WebsiteMarketDeliveryMethod, WebsiteMarketDeliveryMethodId> {

    List<WebsiteMarketDeliveryMethod> findByIdWebsiteMarketIdOrderByDisplayOrderAsc(UUID websiteMarketId);

    /** Whether this market overrides the parent set at all. Empty means inherit. */
    boolean existsByIdWebsiteMarketId(UUID websiteMarketId);

    void deleteByIdWebsiteMarketId(UUID websiteMarketId);
}
