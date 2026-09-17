package com.fashion.commerce.tax.persistence;

import com.fashion.commerce.tax.domain.TaxClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TaxClassRepository extends JpaRepository<TaxClass, UUID> {

    Optional<TaxClass> findByCode(String code);
}
