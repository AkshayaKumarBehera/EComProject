package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

    Optional<ProductVariant> findBySku(String sku);

    List<ProductVariant> findByProductIdOrderByPositionAsc(UUID productId);

    List<ProductVariant> findByProductIdAndStatusOrderByPositionAsc(UUID productId, String status);
}
