package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.PriceList;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PriceListRepository extends JpaRepository<PriceList, UUID> {
    Optional<PriceList> findByCode(String code);
    java.util.List<PriceList> findAllByOrderByCodeAsc();
}
