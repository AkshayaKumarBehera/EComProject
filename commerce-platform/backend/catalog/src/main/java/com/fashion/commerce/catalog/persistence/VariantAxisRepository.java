package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.VariantAxis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VariantAxisRepository extends JpaRepository<VariantAxis, UUID> {

    Optional<VariantAxis> findByCode(String code);
}
