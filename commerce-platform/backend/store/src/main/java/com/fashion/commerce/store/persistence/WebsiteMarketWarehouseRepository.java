package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarketWarehouse;
import com.fashion.commerce.store.domain.WebsiteMarketWarehouseId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WebsiteMarketWarehouseRepository extends JpaRepository<WebsiteMarketWarehouse, WebsiteMarketWarehouseId> {

    List<WebsiteMarketWarehouse> findByIdWebsiteMarketIdOrderByFulfillmentPriorityDesc(UUID websiteMarketId);

    /** Whether this market overrides the parent set at all. Empty means inherit. */
    boolean existsByIdWebsiteMarketId(UUID websiteMarketId);

    void deleteByIdWebsiteMarketId(UUID websiteMarketId);
}
