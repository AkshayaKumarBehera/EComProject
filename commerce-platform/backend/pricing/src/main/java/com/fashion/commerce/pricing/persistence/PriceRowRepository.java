package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.PriceRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PriceRowRepository extends JpaRepository<PriceRow, UUID> {

    /**
     * The bulk twin of {@link #findCandidates}, and deliberately the same shape.
     *
     * <p>Price-group rows are matched here as well as by SKU and product. They
     * were not, and the consequence was a product priced only at group level
     * showing no price on a listing page and a correct one in the cart — two
     * answers to one question, from two queries that were meant to agree.
     */
    @Query("""
        select p from PriceRow p join fetch p.priceList l
        where p.currency = :currency
          and p.minQty <= :maximumQuantity
          and ( p.variantId in :variantIds
             or p.productId in :productIds
             or p.priceGroupId in :priceGroupIds )
          and (p.storeId is null or p.storeId = :storeId)
          and (p.marketId is null or p.marketId = :marketId)
        """)
    List<PriceRow> findBulkCandidates(@Param("variantIds") java.util.Collection<UUID> variantIds,
                                      @Param("productIds") java.util.Collection<UUID> productIds,
                                      @Param("priceGroupIds") java.util.Collection<UUID> priceGroupIds,
                                      @Param("storeId") UUID storeId,
                                      @Param("marketId") UUID marketId,
                                      @Param("currency") String currency,
                                      @Param("maximumQuantity") int maximumQuantity);

    /** Every price ever written for a SKU, active and withdrawn alike — the back office's audit trail. */
    List<PriceRow> findByVariantIdOrderByCreatedAtDesc(UUID variantId);

    /** The style-level equivalent, for a price row created against the whole product. */
    List<PriceRow> findByProductIdOrderByCreatedAtDesc(UUID productId);

    List<PriceRow> findByPriceListIdOrderByCreatedAtDesc(UUID priceListId);

    @Query(value = """
        SELECT * FROM price_row
         WHERE price_list_id = CAST(:priceListId AS uuid)
           AND variant_id IS NOT DISTINCT FROM CAST(:variantId AS uuid)
           AND product_id IS NOT DISTINCT FROM CAST(:productId AS uuid)
           AND price_group_id IS NULL
           AND id IS DISTINCT FROM CAST(:excludeId AS uuid)
           AND (max_qty IS NULL OR max_qty >= :minQty)
           AND (CAST(:maxQty AS integer) IS NULL OR min_qty <= CAST(:maxQty AS integer))
           AND (CAST(:validTo AS timestamptz) IS NULL OR valid_from IS NULL
                OR valid_from < CAST(:validTo AS timestamptz))
           AND (CAST(:validFrom AS timestamptz) IS NULL OR valid_to IS NULL
                OR valid_to > CAST(:validFrom AS timestamptz))
           AND (valid_to IS NULL OR valid_to > CAST(:now AS timestamptz))
        """, nativeQuery = true)
    List<PriceRow> findOverlappingInList(@Param("priceListId") String priceListId,
                                         @Param("variantId") String variantId,
                                         @Param("productId") String productId,
                                         @Param("minQty") int minQty,
                                         @Param("maxQty") Integer maxQty,
                                         @Param("validFrom") java.time.Instant validFrom,
                                         @Param("validTo") java.time.Instant validTo,
                                         @Param("excludeId") String excludeId,
                                         @Param("now") java.time.Instant now);

    /**
     * Every active SKU with its current untargeted base price, if it has one —
     * a repricing worksheet. Only the global, single-unit price is exported
     * (store_id, segment_id null, min_qty = 1); store-specific or quantity-break
     * pricing is a separate, unbuilt kind of bulk edit, not a shortcut taken here.
     */
    @Query(value = """
        SELECT pv.sku, p.code, COALESCE(pt.name, p.code), pv.status, pr.amount, pr.mrp
          FROM product_variant pv
          JOIN product p ON p.id = pv.product_id
          LEFT JOIN product_translation pt ON pt.product_id = p.id AND pt.locale = 'en-IN'
          LEFT JOIN price_row pr ON pr.variant_id = pv.id AND pr.currency = :currency
                                AND pr.store_id IS NULL AND pr.market_id IS NULL
                                AND pr.segment_id IS NULL AND pr.min_qty = 1
                                AND (pr.valid_from IS NULL OR pr.valid_from <= now())
                                AND (pr.valid_to IS NULL OR pr.valid_to > now())
         WHERE pv.status = 'ACTIVE'
         ORDER BY p.code, pv.sku
        """, nativeQuery = true)
    List<Object[]> exportCatalog(@Param("currency") String currency);

    /**
     * Pull every row that COULD apply, then rank in memory. Candidate sets are
     * small (a handful of rows per SKU) and ranking in SQL would need a CASE
     * ladder that is far harder to test than the Java equivalent.
     */
    @Query("""
        select p from PriceRow p
        where p.currency = :currency
          and p.minQty <= :quantity
          and ( p.variantId = :variantId
             or p.productId = :productId
             or p.priceGroupId = :priceGroupId )
          and ( p.storeId is null or p.storeId = :storeId )
          and ( p.marketId is null or p.marketId = :marketId )
        """)
    List<PriceRow> findCandidates(@Param("variantId") UUID variantId,
                                  @Param("productId") UUID productId,
                                  @Param("priceGroupId") UUID priceGroupId,
                                  @Param("storeId") UUID storeId,
                                  @Param("marketId") UUID marketId,
                                  @Param("currency") String currency,
                                  @Param("quantity") int quantity);

    /**
     * Rows that would compete with the one being written.
     *
     * <p>Same target, same currency, same store, same market, same segment, same quantity
     * break, and an overlapping validity window — which is exactly the situation
     * {@code DefaultPriceResolver} calls "a data-entry mistake" and settles in
     * the shopper's favour. Settling it is the right runtime behaviour; letting
     * it be created is not.
     *
     * <p>{@code IS NOT DISTINCT FROM} rather than {@code =}: every one of these
     * columns is nullable, and a null store must match a null store rather than
     * matching nothing. Plain equality silently returns no rows and the check
     * passes for exactly the cases it exists to catch.
     *
     * <p>The window test is the standard half-open overlap, with null meaning
     * unbounded: two intervals overlap unless one ends at or before the other
     * begins.
     *
     * <p>Rows that have already ended are excluded, and that is not a shortcut.
     * Selling happens now or later, so two prices only genuinely compete if both
     * could still apply to a sale. Without this, withdrawing a price and setting
     * a new one was refused — the withdrawn row and an open-ended replacement
     * overlap in the past, where nothing can be sold anyway.
     */
    @Query(value = """
        SELECT * FROM price_row
         WHERE currency = :currency
           AND min_qty = :minQty
           AND variant_id     IS NOT DISTINCT FROM CAST(:variantId AS uuid)
           AND product_id     IS NOT DISTINCT FROM CAST(:productId AS uuid)
           AND price_group_id IS NOT DISTINCT FROM CAST(:priceGroupId AS uuid)
           AND store_id       IS NOT DISTINCT FROM CAST(:storeId AS uuid)
           AND market_id      IS NOT DISTINCT FROM CAST(:marketId AS uuid)
           AND segment_id     IS NOT DISTINCT FROM CAST(:segmentId AS uuid)
           AND id IS DISTINCT FROM CAST(:excludeId AS uuid)
           AND (CAST(:validTo AS timestamptz)   IS NULL OR valid_from IS NULL
                OR valid_from < CAST(:validTo AS timestamptz))
           AND (CAST(:validFrom AS timestamptz) IS NULL OR valid_to IS NULL
                OR valid_to > CAST(:validFrom AS timestamptz))
           AND (valid_to IS NULL OR valid_to > CAST(:now AS timestamptz))
        """, nativeQuery = true)
    List<PriceRow> findOverlapping(@Param("variantId") String variantId,
                                   @Param("productId") String productId,
                                   @Param("priceGroupId") String priceGroupId,
                                   @Param("storeId") String storeId,
                                   @Param("marketId") String marketId,
                                   @Param("segmentId") String segmentId,
                                   @Param("currency") String currency,
                                   @Param("minQty") int minQty,
                                   @Param("validFrom") java.time.Instant validFrom,
                                   @Param("validTo") java.time.Instant validTo,
                                   @Param("excludeId") String excludeId,
                                   @Param("now") java.time.Instant now);

    /**
     * Every price row belonging to any variant of one product, with its SKU.
     *
     * <p>One query rather than a lookup per variant: a style in five sizes and
     * three colours is fifteen SKUs, and the screen listing them needs a price
     * against each.
     */
    @Query(value = """
        SELECT pv.id AS variant_id, pv.sku AS sku, r.id AS id,
               r.amount, r.mrp, r.currency, r.market_id, r.min_qty,
               r.valid_from, r.valid_to, r.row_version
          FROM price_row r
          JOIN product_variant pv ON pv.id = r.variant_id
         WHERE pv.product_id = :productId
         ORDER BY pv.sku, r.currency, r.min_qty
        """, nativeQuery = true)
    List<Object[]> findForProductVariants(@Param("productId") UUID productId);
}
