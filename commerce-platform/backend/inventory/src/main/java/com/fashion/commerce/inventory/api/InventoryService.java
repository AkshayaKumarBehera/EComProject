package com.fashion.commerce.inventory.api;

import java.util.List;
import java.util.UUID;

public interface InventoryService {

    /** Every warehouse holding this SKU, whatever its stock — the back office's own stock view. */
    List<AdminStockLevel> levelsFor(UUID variantId);

    record AdminStockLevel(UUID warehouseId, String warehouseCode, String warehouseName,
                           int quantityOnHand, int quantityReserved, int safetyStock,
                           int quantityAvailable) {}

    /**
     * Every warehouse holding any of a product's variants.
     *
     * <p>A product's stock is the stock of its SKUs, so the row is a variant in
     * a warehouse rather than a product in one. Summing to the product would
     * hide the case that actually matters — a style that looks well stocked
     * because one size is, while the size the shopper wants is gone.
     *
     * @param warehouseActive an inactive warehouse still holds what it holds,
     *        and its stock still shows here, but nothing is sold from it. Saying
     *        so is the difference between "we have none" and "we have 40 in a
     *        warehouse that is switched off".
     * @param quantityAvailable on hand minus reserved minus safety stock. May be
     *        negative — more has been sold than a stock count found — and that
     *        is reported rather than clamped, because the clamp belongs to
     *        sourcing and hiding it here would hide the discrepancy.
     */
    record ProductStockLevel(UUID variantId, String sku,
                             UUID warehouseId, String warehouseCode, String warehouseName,
                             boolean warehouseActive,
                             int quantityOnHand, int quantityReserved, int safetyStock,
                             int quantityAvailable) {}

    /** Stock for every variant of one product, across every warehouse holding it. */
    List<ProductStockLevel> levelsForProduct(String productCode);

    /** Available to promise: on-hand minus reserved minus safety stock. */
    int available(UUID variantId, UUID warehouseId);

    /**
     * Available across every location this store can source from.
     *
     * <p>What a product page needs: a customer asks whether a size can be
     * bought, not from which warehouse. Summing here rather than in the UI keeps
     * the safety-stock subtraction in one place.
     */
    int availableInStore(UUID variantId, UUID storeId);

    /**
     * Availability counting only the warehouses this market sources from.
     *
     * <p>Availability and sourcing must agree: stock in a warehouse the market
     * does not source from is not stock the shopper can be sold, and offering it
     * produces an order that cannot be allocated. A null market, or a market
     * that restricts nothing, counts every store warehouse.
     */
    int availableInMarket(UUID variantId, UUID storeId, UUID websiteMarketId);

    /**
     * The bulk form, so a listing's in-stock badges agree with the product page.
     *
     * <p>A null market counts every store warehouse, exactly as the store-scoped
     * batch read does.
     */
    java.util.Map<UUID, Integer> availableInMarket(java.util.Collection<UUID> variantIds,
                                                   UUID storeId, UUID websiteMarketId);

    /**
     * Collection points this market sources from.
     *
     * <p>A market that restricts its warehouses restricts collection too:
     * offering a pickup point the market does not source from sends a shopper to
     * a shop that was never going to be sent the parcel.
     */
    java.util.List<StockLocation> collectionPointsFor(UUID variantId, UUID storeId,
                                                      UUID websiteMarketId,
                                                      Double latitude, Double longitude);

    /**
     * Availability for many SKUs at once.
     *
     * <p>Exists for indexing. Asking per variant is fine on a product page and
     * ruinous over ten thousand products, where it is the difference between one
     * query and forty thousand.
     */
    java.util.Map<UUID, Integer> availableInStore(java.util.Collection<UUID> variantIds,
                                                  UUID storeId);

    /**
     * Where a product can be collected, nearest first.
     *
     * <p>Only locations that actually offer collection are considered: a
     * distribution centre holding a thousand units is not somewhere a shopper
     * can walk into, and listing it would send them to a loading bay.
     *
     * @param latitude  null for a non-geographic search, in which case ordering
     *                  falls back to the store's own sourcing priority
     */
    java.util.List<StockLocation> collectionPointsFor(UUID variantId, UUID storeId,
                                                      Double latitude, Double longitude);

    /**
     * Every place in a store that offers collection, regardless of product.
     *
     * <p>What a site-configuration answer lists. Availability is not meaningful
     * without a product, so it is reported as zero and should not be read as
     * "out of stock" — the caller asked where the shops are, not what is in them.
     */
    java.util.List<StockLocation> collectionPointsIn(UUID storeId);

    /** One named collection point's stock, or empty if it does not offer collection. */
    java.util.Optional<StockLocation> collectionPointFor(UUID variantId, String storeName);

    /**
     * Reserve at CHECKOUT INITIATION, not add-to-cart (spike A-1) — reserving
     * earlier locks stock behind abandoned carts, which is fatal in a flash sale.
     *
     * @return true if the reservation succeeded; false if stock ran out.
     */
    boolean reserve(UUID variantId, UUID warehouseId, int quantity,
                    ReservationRef ref, java.time.Duration ttl);

    /**
     * Completes a sale against a previously held reservation. On-hand and
     * reserved stock are decremented together, so a POS payment immediately
     * changes the same central availability seen by online shoppers.
     */
    void commit(UUID reservationId);

    void release(UUID reservationId);

    /**
     * Releases every active reservation held against one reference — an
     * order being cancelled, say — without the caller needing to know how
     * many lines it has or their individual reservation ids.
     */
    void releaseAllFor(String referenceType, UUID referenceId);

    /**
     * Goods in: adds to what is physically held at a location.
     *
     * <p>Additive rather than absolute, because a delivery arriving is an event
     * with a quantity of its own. Two receipts landing together must sum, and
     * setting a total instead makes the second silently discard the first.
     */
    void receive(UUID variantId, UUID warehouseId, int quantity);

    /**
     * Sets on-hand to what a stock count actually found.
     *
     * <p>Absolute rather than additive, and that is the whole difference from
     * {@link #receive}: a count is an assertion about reality, not a delta, and
     * it is how shrinkage and damage get corrected. Reservations are untouched —
     * stock already promised to an order does not disappear because a shelf was
     * miscounted.
     */
    void adjust(UUID variantId, UUID warehouseId, int countedQuantity, String reason);

    /** How much stock is held back from online sale for walk-in demand. */
    void setSafetyStock(UUID variantId, UUID warehouseId, int safetyStock);

    /**
     * SKU/warehouse pairs where on-hand minus reserved has hit or dropped below
     * the safety buffer. Only counts locations where a safety stock policy was
     * actually set — a SKU nobody has configured is not "low", it is unmanaged.
     */
    long countLowStock();

    record ReservationRef(String type, UUID id) {}
}
