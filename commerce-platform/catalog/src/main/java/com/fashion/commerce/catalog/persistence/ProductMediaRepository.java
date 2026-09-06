package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductMedia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProductMediaRepository extends JpaRepository<ProductMedia, UUID> {

    List<ProductMedia> findByProductIdAndVariantIdOrderByPositionAsc(UUID productId, UUID variantId);

    List<ProductMedia> findByProductIdAndVariantIdIsNullOrderByPositionAsc(UUID productId);

    List<ProductMedia> findByProductIdAndMedia_Id(UUID productId, UUID mediaId);
}
