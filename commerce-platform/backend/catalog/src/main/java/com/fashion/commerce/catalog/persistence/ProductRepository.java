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

    /**
     * The same read, narrowed by market.
     *
     * <p>A product withdrawn in this market is not found at all, for the same
     * reason an unpublished one is not: "exists but you may not buy it here" and
     * "does not exist" must be indistinguishable, or the difference between them
     * can be probed.
     *
     * <p>A null market resolves store-wide, which is what every caller meant
     * before markets existed.
     */
    @Query("""
        select p from Product p
         where p.code = :code
           and exists (select 1 from ProductStore ps
                        where ps.productId = p.id
                          and ps.storeId = :storeId
                          and ps.visible = true)
           and ( :marketId is null
              or not exists (select 1 from ProductMarket pm
                              where pm.id.productId = p.id
                                and pm.id.marketId = :marketId
                                and pm.available = false) )
        """)
    Optional<Product> findByCodeVisibleInMarket(@Param("code") String code,
                                                @Param("storeId") UUID storeId,
                                                @Param("marketId") UUID marketId);
}
