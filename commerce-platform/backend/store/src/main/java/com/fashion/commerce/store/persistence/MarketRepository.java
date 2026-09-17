package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.Market;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MarketRepository extends JpaRepository<Market, UUID> {
    Optional<Market> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
