package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.MarketCountry;
import com.fashion.commerce.store.domain.MarketCountryId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketCountryRepository extends JpaRepository<MarketCountry, MarketCountryId> {
    List<MarketCountry> findByIdMarketIdOrderByIdCountryCode(UUID marketId);
    Optional<MarketCountry> findByIdMarketIdAndPrimaryTrue(UUID marketId);
    long countByIdMarketId(UUID marketId);
    boolean existsByIdMarketIdAndIdCountryCode(UUID marketId, String countryCode);
}
