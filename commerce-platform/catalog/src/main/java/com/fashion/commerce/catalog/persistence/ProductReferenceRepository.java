package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductReference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProductReferenceRepository extends JpaRepository<ProductReference, UUID> {

    List<ProductReference> findBySourceProductIdAndReferenceTypeAndActiveTrueOrderByPositionAsc(
        UUID sourceProductId, String referenceType);

    Optional<ProductReference> findBySourceProductIdAndTargetProductIdAndReferenceType(
        UUID sourceProductId, UUID targetProductId, String referenceType);
}
