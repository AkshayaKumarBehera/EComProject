package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.TaxClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TaxClassRepository extends JpaRepository<TaxClass, UUID> {

    Optional<TaxClass> findByCode(String code);
}
