package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteMarketLanguage;
import com.fashion.commerce.store.domain.WebsiteMarketLanguageId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebsiteMarketLanguageRepository
        extends JpaRepository<WebsiteMarketLanguage, WebsiteMarketLanguageId> {
    List<WebsiteMarketLanguage> findByIdWebsiteMarketIdOrderByIdLocale(UUID websiteMarketId);
    Optional<WebsiteMarketLanguage> findByIdWebsiteMarketIdAndPrimaryTrue(UUID websiteMarketId);
    boolean existsByIdWebsiteMarketIdAndIdLocaleAndEnabledTrue(UUID websiteMarketId, String locale);
}
