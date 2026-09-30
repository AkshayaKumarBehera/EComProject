package com.fashion.commerce.inventory.persistence;

import com.fashion.commerce.inventory.domain.StockLevel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface StockLevelRepository extends JpaRepository<StockLevel, UUID> {

    Optional<StockLevel> findByVariantIdAndWarehouseId(UUID variantId, UUID warehouseId);

    /** Every warehouse holding this SKU — the back office's own stock-by-location view. */
    List<StockLevel> findByVariantId(UUID variantId);

    /**
     * The core oversell guard: a single conditional UPDATE.
     *
     * Correctness does not depend on what this thread previously read — the
     * WHERE clause re-checks availability at write time, atomically. Returns the
     * number of rows updated, so 0 means "someone else took the last one".
     *
     * A pessimistic SELECT ... FOR UPDATE would also be correct, but it
     * serialises every shopper on the hot SKU — exactly the wrong behaviour in
     * the flash sale this platform has to survive.
     */
    /**
     * Available across the store's sourcing locations.
     *
     * <p>Mirrors {@code StockLevel.available()} — on hand minus reserved minus
     * safety stock — and clamps each location at zero so an over-reserved
     * warehouse cannot subtract from a healthy one.
     */
    @Query(value = """
        SELECT COALESCE(SUM(GREATEST(s.quantity_on_hand - s.quantity_reserved - s.safety_stock, 0)), 0)
          FROM stock_level s
          JOIN store_warehouse sw ON sw.warehouse_id = s.warehouse_id
          JOIN warehouse w        ON w.id = s.warehouse_id AND w.active
         WHERE s.variant_id = :variantId AND sw.store_id = :storeId
        """, nativeQuery = true)
    int availableInStore(@Param("variantId") UUID variantId, @Param("storeId") UUID storeId);

    /**
     * The same sum, counting only warehouses this market sources from.
     *
     * <p>Availability has to agree with sourcing or the storefront lies: stock
     * sitting in a warehouse the market does not source from is not stock the
     * shopper can be sold, and showing it produces an order that cannot be
     * allocated.
     *
     * <p>A null market, or a market with no override rows, counts every store
     * warehouse — the inherit case.
     */
    @Query(value = """
        SELECT COALESCE(SUM(GREATEST(s.quantity_on_hand - s.quantity_reserved - s.safety_stock, 0)), 0)
          FROM stock_level s
          JOIN store_warehouse sw ON sw.warehouse_id = s.warehouse_id
          JOIN warehouse w        ON w.id = s.warehouse_id AND w.active
         WHERE s.variant_id = :variantId AND sw.store_id = :storeId
           AND ( CAST(:websiteMarketId AS uuid) IS NULL
              OR NOT EXISTS (SELECT 1 FROM website_market_warehouse any_row
                              WHERE any_row.website_market_id = CAST(:websiteMarketId AS uuid))
              OR EXISTS (SELECT 1 FROM website_market_warehouse pick
                          WHERE pick.website_market_id = CAST(:websiteMarketId AS uuid)
                            AND pick.warehouse_id = w.id AND pick.enabled) )
        """, nativeQuery = true)
    int availableInMarket(@Param("variantId") UUID variantId, @Param("storeId") UUID storeId,
                          @Param("websiteMarketId") UUID websiteMarketId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update StockLevel s
           set s.quantityReserved = s.quantityReserved + :qty
         where s.id = :id
           and (s.quantityOnHand - s.quantityReserved - s.safetyStock) >= :qty
        """)
    int tryReserve(@Param("id") UUID id, @Param("qty") int qty);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update StockLevel s
           set s.quantityReserved = s.quantityReserved - :qty
         where s.id = :id and s.quantityReserved >= :qty
        """)
    int release(@Param("id") UUID id, @Param("qty") int qty);

    /** Atomically turns a reservation into a completed sale. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update StockLevel s
           set s.quantityOnHand = s.quantityOnHand - :qty,
               s.quantityReserved = s.quantityReserved - :qty
         where s.id = :id
           and s.quantityOnHand >= :qty
           and s.quantityReserved >= :qty
        """)
    int consumeReserved(@Param("id") UUID id, @Param("qty") int qty);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockLevel s where s.id = :id")
    Optional<StockLevel> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Compares on-hand minus reserved against the safety buffer for the same
     * row — arithmetic a derived method name cannot express, since it can only
     * compare a column against a passed-in parameter, not against another
     * column of the same row.
     */
    @Query(value = """
        SELECT count(*) FROM stock_level
         WHERE safety_stock > 0 AND (quantity_on_hand - quantity_reserved) <= safety_stock
        """, nativeQuery = true)
    long countLowStock();

    /**
     * Available-to-promise per variant across a store's sourcing locations.
     *
     * <p>Clamped at zero per location before summing, so a warehouse that has
     * oversold cannot mask stock sitting in another one.
     */
    @Query(value = """
        SELECT s.variant_id,
               COALESCE(SUM(GREATEST(s.quantity_on_hand - s.quantity_reserved
                                     - s.safety_stock, 0)), 0) AS available
          FROM stock_level s
          JOIN store_warehouse sw ON sw.warehouse_id = s.warehouse_id
          JOIN warehouse w ON w.id = s.warehouse_id
         WHERE s.variant_id = ANY(:variantIds) AND sw.store_id = :storeId
           AND w.active AND w.sourcing_enabled
         GROUP BY s.variant_id
        """, nativeQuery = true)
    List<Object[]> availableInStoreRows(@Param("variantIds") UUID[] variantIds,
                                        @Param("storeId") UUID storeId);

    default Map<UUID, Integer> availableInStoreBatch(Collection<UUID> variantIds, UUID storeId) {
        return availableInMarketBatch(variantIds, storeId, null);
    }

    /**
     * The bulk read, counting only warehouses this market sources from.
     *
     * <p>Exists so a grid's in-stock badges cannot disagree with the product
     * page's number. The single-variant read was market-aware first, which left
     * a listing claiming stock the market could not source — the same figure,
     * two answers, depending only on which page a shopper was looking at.
     */
    @Query(value = """
        SELECT s.variant_id,
               COALESCE(SUM(GREATEST(s.quantity_on_hand - s.quantity_reserved
                                     - s.safety_stock, 0)), 0) AS available
          FROM stock_level s
          JOIN store_warehouse sw ON sw.warehouse_id = s.warehouse_id
          JOIN warehouse w ON w.id = s.warehouse_id
         WHERE s.variant_id = ANY(:variantIds) AND sw.store_id = :storeId
           AND w.active AND w.sourcing_enabled
           AND ( CAST(:websiteMarketId AS uuid) IS NULL
              OR NOT EXISTS (SELECT 1 FROM website_market_warehouse any_row
                              WHERE any_row.website_market_id = CAST(:websiteMarketId AS uuid))
              OR EXISTS (SELECT 1 FROM website_market_warehouse pick
                          WHERE pick.website_market_id = CAST(:websiteMarketId AS uuid)
                            AND pick.warehouse_id = w.id AND pick.enabled) )
         GROUP BY s.variant_id
        """, nativeQuery = true)
    List<Object[]> availableInMarketRows(@Param("variantIds") UUID[] variantIds,
                                         @Param("storeId") UUID storeId,
                                         @Param("websiteMarketId") UUID websiteMarketId);

    default Map<UUID, Integer> availableInMarketBatch(Collection<UUID> variantIds, UUID storeId,
                                                      UUID websiteMarketId) {
        if (variantIds.isEmpty()) return Map.of();
        Map<UUID, Integer> available = new HashMap<>();
        for (Object[] row : availableInMarketRows(variantIds.toArray(UUID[]::new),
                                                  storeId, websiteMarketId)) {
            available.put((UUID) row[0], ((Number) row[1]).intValue());
        }
        return available;
    }

    /**
     * Every stock row for one product's variants, with its warehouse.
     *
     * <p>One query rather than a level lookup per variant: a style with five
     * sizes in three colours is fifteen SKUs, and asking per SKU is the N+1 that
     * only shows itself once a catalogue is real.
     *
     * <p>Ordered by SKU then warehouse so the list reads as a grid, and includes
     * warehouses that are switched off — their stock exists, it just cannot be
     * sold, which is a thing the screen has to be able to say.
     */
    @Query(value = """
        SELECT pv.id AS variant_id, pv.sku AS sku,
               w.id AS warehouse_id, w.code AS warehouse_code, w.name AS warehouse_name,
               w.active AS warehouse_active,
               s.quantity_on_hand, s.quantity_reserved, s.safety_stock,
               (s.quantity_on_hand - s.quantity_reserved - s.safety_stock) AS quantity_available
          FROM stock_level s
          JOIN product_variant pv ON pv.id = s.variant_id
          JOIN product p          ON p.id = pv.product_id
          JOIN warehouse w        ON w.id = s.warehouse_id
         WHERE p.code = :productCode
         ORDER BY pv.sku, w.code
        """, nativeQuery = true)
    List<Object[]> findByProductCode(@Param("productCode") String productCode);
}
