package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductAttributeValue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProductAttributeValueRepository
        extends JpaRepository<ProductAttributeValue, UUID> {

    List<ProductAttributeValue> findByProductIdOrderByPositionAsc(UUID productId);

    List<ProductAttributeValue> findByProductIdAndAttributeId(UUID productId, UUID attributeId);

    void deleteByProductIdAndAttributeId(UUID productId, UUID attributeId);
}
