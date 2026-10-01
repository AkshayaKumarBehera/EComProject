package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.Catalog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CatalogRepository extends JpaRepository<Catalog, UUID> {

    Optional<Catalog> findByCode(String code);

    /**
     * The catalog a category lands in when its creator names none.
     *
     * <p>A partial unique index guarantees there is at most one, so this cannot
     * silently pick between candidates.
     */
    Optional<Catalog> findByDefaultCatalogTrue();

    /** The catalogs a store carries, in the order the store lists them. */
    @Query(value = """
        SELECT c.* FROM catalog c
          JOIN store_catalog sc ON sc.catalog_id = c.id
          JOIN store s          ON s.id = sc.store_id
         WHERE s.code = :storeCode AND c.status = 'ACTIVE'
         ORDER BY sc.position, c.code
        """, nativeQuery = true)
    List<Catalog> findByStoreCode(String storeCode);
}
