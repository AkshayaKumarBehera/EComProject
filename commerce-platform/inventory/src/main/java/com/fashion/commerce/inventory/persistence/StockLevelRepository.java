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
        if (variantIds.isEmpty()) return Map.of();
        Map<UUID, Integer> available = new HashMap<>();
        for (Object[] row : availableInStoreRows(variantIds.toArray(UUID[]::new), storeId)) {
            available.put((UUID) row[0], ((Number) row[1]).intValue());
        }
        return available;
    }
}
