package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarketPaymentMethod;
import com.fashion.commerce.store.domain.WebsiteMarketPaymentMethodId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WebsiteMarketPaymentMethodRepository extends JpaRepository<WebsiteMarketPaymentMethod, WebsiteMarketPaymentMethodId> {

    List<WebsiteMarketPaymentMethod> findByIdWebsiteMarketIdOrderByDisplayOrderAsc(UUID websiteMarketId);

    /** Whether this market overrides the parent set at all. Empty means inherit. */
    boolean existsByIdWebsiteMarketId(UUID websiteMarketId);

    void deleteByIdWebsiteMarketId(UUID websiteMarketId);
}
