package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

/** Package-private by convention: repositories are never a cross-module surface. */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByCode(String code);

    /** The back office's own browse — every status, matched by code fragment. */
    Page<Product> findByCodeContainingIgnoreCase(String code, Pageable pageable);

    /**
     * {@code distinct} matters here rather than being defensive noise: in a DAG a
     * product assigned to two categories that share an ancestor is reachable twice,
     * and a duplicated tile on a listing page is a visible bug.
     */
    @Query("select distinct p from Product p join p.categories c where c.id in :categoryIds")
    List<Product> findByCategoryIdIn(@Param("categoryIds") Collection<UUID> categoryIds);

    /** Store-scoped read: a product hidden in this store must not be found at all. */
    @Query("""
        select p from Product p
         where p.code = :code
           and exists (select 1 from ProductStore ps
                        where ps.productId = p.id
                          and ps.storeId = :storeId
                          and ps.visible = true)
        """)
    Optional<Product> findByCodeVisibleIn(@Param("code") String code,
                                          @Param("storeId") UUID storeId);
}
