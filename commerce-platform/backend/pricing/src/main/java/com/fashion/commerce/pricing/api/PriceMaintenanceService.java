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

    /** Creates a manual/import/contract entry inside an explicit contextual Price List. */
    UUID createEntry(PriceEntryCommand command, String actor);

    /** Entries in one contextual list, newest first, including expired history. */
    List<AdminPriceEntry> listForPriceList(UUID priceListId);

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
     *
     * <p>{@code expectedVersion} is the row as the caller last saw it. Price
     * lists, rules and overrides have all been version-checked since they were
     * written; entries were the one write left where two merchandisers editing
     * the same row meant the later save won with nothing said. What that costs
     * is a published price nobody chose.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 409 when the
     *         row has moved on since it was read.
     */
    void reprice(UUID priceRowId, long expectedVersion, BigDecimal amount, BigDecimal mrp,
                 String actor);

    /**
     * Ends a price now, rather than deleting it.
     *
     * <p>What something cost last Tuesday is the answer to a customer dispute, a
     * chargeback and a tax query. Closing the window keeps that answer; a delete
     * destroys it, and the row is referenced by nothing that would stop you.
     *
     * <p>Version-checked for the same reason as {@link #reprice}: ending a price
     * somebody else has just corrected withdraws a figure the operator never
     * saw.
     */
    void withdraw(UUID priceRowId, long expectedVersion, String actor);

    /** Every price row ever written for this SKU, newest first — active and withdrawn alike. */
    List<AdminPriceRow> listForVariant(UUID variantId);

    /** The style-level equivalent, for rows created against the whole product. */
    List<AdminPriceRow> listForProduct(UUID productId);

    record AdminPriceRow(UUID id, BigDecimal amount, BigDecimal mrp, String currency,
                         UUID storeId, UUID marketId, UUID segmentId, int minQty,
                         Instant validFrom, Instant validTo, boolean active, long version) {}

    /**
     * One variant's own price row, with the SKU it belongs to.
     *
     * <p>Carries {@code variantId} because the caller is listing a product's
     * variants and needs to put each price beside its SKU. Reading them one
     * variant at a time is the N+1 a style in five sizes and three colours makes
     * expensive.
     */
    record VariantPriceRow(UUID variantId, String sku, UUID id, BigDecimal amount, BigDecimal mrp,
                           String currency, UUID marketId, int minQty, boolean active,
                           long version) {}

    /**
     * Prices belonging to a product's variants — not the product's own.
     *
     * <p>The two are different things and both are real: a style price is what
     * every variant falls back to, a variant price overrides it for one SKU.
     * {@link #listForProduct} returns the former; this returns the latter.
     */
    List<VariantPriceRow> listForProductVariants(UUID productId);

    record PriceEntryCommand(UUID priceListId, UUID variantId, UUID productId,
                             int minQuantity, Integer maxQuantity,
                             BigDecimal listPrice, BigDecimal sellingPrice,
                             PriceSource source, Instant validFrom, Instant validTo) {}

    record AdminPriceEntry(UUID id, UUID priceListId, UUID variantId, UUID productId,
                           int minQuantity, Integer maxQuantity,
                           BigDecimal listPrice, BigDecimal sellingPrice, String currency,
                           PriceSource source, boolean merchantOverride,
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
