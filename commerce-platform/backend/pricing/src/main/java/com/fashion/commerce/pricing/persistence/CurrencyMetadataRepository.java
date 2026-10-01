package com.fashion.commerce.pricing.persistence;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CurrencyMetadataRepository extends Repository<com.fashion.commerce.pricing.domain.PriceList, java.util.UUID> {
    @Query(value = "SELECT display_digits FROM currency WHERE code = :code", nativeQuery = true)
    Optional<Integer> displayDigits(@Param("code") String code);
}
