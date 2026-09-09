package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.TaxRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaxRateRepository extends JpaRepository<TaxRate, UUID> {
    List<TaxRate> findByTaxClassId(UUID taxClassId);

    List<TaxRate> findByTaxClassIdOrderByValidFromDesc(UUID taxClassId);
}
