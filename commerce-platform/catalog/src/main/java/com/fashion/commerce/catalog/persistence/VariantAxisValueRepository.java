package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.VariantAxisValue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * A value is normally reached through its {@code VariantAxis} (cascade ALL),
 * but the admin create-flow needs the new row's generated id back
 * immediately — to write its translation — so it saves the value directly
 * rather than relying on the parent's cascade to have flushed by the time
 * it reads {@code getId()}.
 */
public interface VariantAxisValueRepository extends JpaRepository<VariantAxisValue, UUID> {}
