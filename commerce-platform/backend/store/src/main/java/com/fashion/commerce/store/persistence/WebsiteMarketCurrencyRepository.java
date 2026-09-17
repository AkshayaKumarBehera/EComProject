package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarketCurrency;
import com.fashion.commerce.store.domain.WebsiteMarketCurrencyId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebsiteMarketCurrencyRepository
        extends JpaRepository<WebsiteMarketCurrency, WebsiteMarketCurrencyId> {
    List<WebsiteMarketCurrency> findByIdWebsiteMarketIdOrderByIdCurrency(UUID websiteMarketId);
    Optional<WebsiteMarketCurrency> findByIdWebsiteMarketIdAndPrimaryTrue(UUID websiteMarketId);
    boolean existsByIdWebsiteMarketIdAndIdCurrencyAndEnabledTrue(UUID websiteMarketId, String currency);
}
