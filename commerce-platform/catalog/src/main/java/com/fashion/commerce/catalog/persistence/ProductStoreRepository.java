package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductStore;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProductStoreRepository extends JpaRepository<ProductStore, ProductStore.Key> {

    Optional<ProductStore> findByProductIdAndStoreId(UUID productId, UUID storeId);

    List<ProductStore> findByStoreIdAndVisibleTrue(UUID storeId);
}
