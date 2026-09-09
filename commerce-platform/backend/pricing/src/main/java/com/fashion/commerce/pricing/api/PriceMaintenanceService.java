package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Putting prices on things — the write half of pricing.
 *
 * <p>Until this existed, price rows were saved straight through the repository.
 * That meant nothing validated them, nothing announced them, and a price above
 * MRP or two rows contradicting each other reached the shopper unchallenged.
 *
 * <p>Price groups are deliberately not exposed here. {@code price_row} supports
 * them and the resolver honours them, but a group price changes what a large,
 * unbounded set of products costs, and announcing that correctly means expanding
 * the group at write time. Nothing uses group pricing yet, so the seam is left
 * closed rather than half-built.
 */
public interface PriceMaintenanceService {

    /** Prices one SKU. Beats a style-level price for that SKU. */
    UUID priceVariant(UUID variantId, PriceCommand command);

    /** Prices a whole style — every SKU that has no price of its own. */
    UUID priceProduct(UUID productId, PriceCommand command);

    /**
     * Changes an existing row's money without touching its targeting or window.
     *
     * <p>Separate from {@code price*} because correcting a typo and scheduling a
     * sale are different acts: one should not silently create a second row that
     * then contradicts the first.
     */
    void reprice(UUID priceRowId, BigDecimal amount, BigDecimal mrp);

    /**
     * Ends a price now, rather than deleting it.
     *
     * <p>What something cost last Tuesday is the answer to a customer dispute, a
     * chargeback and a tax query. Closing the window keeps that answer; a delete
     * destroys it, and the row is referenced by nothing that would stop you.
     */
    void withdraw(UUID priceRowId);

    /** Every price row ever written for this SKU, newest first — active and withdrawn alike. */
    List<AdminPriceRow> listForVariant(UUID variantId);

    /** The style-level equivalent, for rows created against the whole product. */
    List<AdminPriceRow> listForProduct(UUID productId);

    record AdminPriceRow(UUID id, BigDecimal amount, BigDecimal mrp, String currency,
                         UUID storeId, UUID segmentId, int minQty,
                         Instant validFrom, Instant validTo, boolean active) {}

    record CatalogPriceRow(String sku, String productCode, String productName,
                           String variantStatus, BigDecimal amount, BigDecimal mrp) {}

    /**
     * Every active SKU and its current base price, if it has one — a
     * repricing worksheet a merchandiser edits and feeds back through bulk
     * import. {@code amount}/{@code mrp} are null for a SKU that has never
     * been priced, not zero: zero would read as "free".
     */
    List<CatalogPriceRow> exportCatalog(String currency);
}
