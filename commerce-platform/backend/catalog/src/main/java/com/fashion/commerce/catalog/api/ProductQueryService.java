package com.fashion.commerce.catalog.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The only surface other modules may call. Implementation stays package-private. */
public interface ProductQueryService {

    Optional<ProductSummary> findByCode(String code);

    /** By id, for callers holding a stored reference — a wishlist entry, an order line. */
    Optional<ProductSummary> findById(UUID productId);

    /**
     * Store-scoped read. Returns empty for a product that exists but is not
     * published here — deliberately indistinguishable from "does not exist", so
     * an unreleased style cannot be confirmed by probing one brand's storefront.
     */
    Optional<ProductSummary> findByCodeInStore(String code, UUID storeId);

    /**
     * Store-scoped read narrowed by market.
     *
     * <p>A product withdrawn in this market reads as absent, exactly as an
     * unpublished one does — the two must stay indistinguishable or the
     * difference can be probed. A null market resolves store-wide.
     */
    Optional<ProductSummary> findByCodeInMarket(String code, UUID storeId, UUID marketId);

    /**
     * Of these products, the ones withdrawn in this market.
     *
     * <p>Withdrawals rather than availabilities: they are the exception, so the
     * answer stays small however large the catalogue is. Callers filter their
     * own result sets with it rather than re-querying per product.
     */
    java.util.Set<UUID> withdrawnInMarket(UUID marketId, java.util.Collection<UUID> productIds);

    /** The product page's words: name, summary and description in one read. */
    Optional<ProductCopy> copyFor(String code, String locale);

    /** Sellable SKUs of a style, in merchandiser order. Feeds the price rollup. */
    List<UUID> sellableVariantIds(String productCode);

    /**
     * Sellable SKUs of a style with their axis values, in merchandiser order.
     *
     * <p>The product page needs this to render a size or colour picker; without
     * it there is nothing for a customer to choose.
     */
    List<VariantOption> variantsOf(String productCode);

    /**
     * Whether this product may be sent back at all.
     *
     * <p>Innerwear, pierced jewellery and altered garments are routinely
     * non-returnable. Kept as a question rather than a field on
     * {@link ProductSummary} because only the returns flow asks it, and widening
     * a record carried by every listing tile to answer one caller is how those
     * records grow.
     */
    boolean isReturnable(UUID productId);

    /** Everything the cart and order snapshot need about one SKU. */
    Optional<VariantSummary> findVariant(UUID variantId);

    /**
     * The one image a cart line or order line shows beside its name.
     *
     * <p>Not carried on {@link VariantSummary} itself: that record is deliberately
     * narrow — enough to price, tax and snapshot a SKU — and a cart line is the
     * only caller that also needs a picture. Resolves through the same gallery a
     * product page uses, so a cart never shows artwork the page itself would not.
     */
    Optional<String> primaryImageUrl(UUID variantId);

    /**
     * The SKU a client named, which may be a variant code or a style code.
     *
     * <p>A style resolves only when it has exactly one variant. Anything else is
     * ambiguous, and choosing a size on the customer's behalf is not a decision
     * an API should make silently — better to report that the code names a style
     * and let the client ask which one.
     */
    Optional<VariantSummary> findVariantByCode(String code);

    /**
     * Every product in the catalogue, any status — draft, active or archived
     * — newest-code-first is not the point here; a merchandiser browsing this
     * needs everything, not just what a shopper could already find. {@code q},
     * when given, matches against the product code.
     */
    AdminProductPage findAll(int page, int size, String q);

    /** A page of {@link ProductSummary}, spelled out rather than a library type the web layer would have to import. */
    record AdminProductPage(List<ProductSummary> items, long totalCount, int page, int size) {}

    /**
     * One product's visibility in one store, for the publication view — the
     * re-scoped "Catalog Management" screen. There is no separate
     * Catalog/CatalogVersion entity here (see the V1 migration's own header):
     * a product either has a {@code product_store} row for this store or it
     * doesn't, and {@code publishedAt} is null until the first time it did.
     */
    record AdminPublicationRow(UUID productId, String code, String name, String status,
                               boolean visible, Instant publishedAt) {}

    record AdminPublicationPage(List<AdminPublicationRow> items, long totalCount, int page, int size) {}

    /** Every product, any status, with its visibility in {@code storeId} — not just what is already published there. */
    AdminPublicationPage publicationsIn(UUID storeId, int page, int size, String q);

    /** {@link #publicationsIn}'s own shape, one level down at the Website. */
    AdminPublicationPage publicationsInWebsite(UUID websiteId, int page, int size, String q);

    /**
     * The same shape for a market, where {@code visible} means "still sold here".
     *
     * <p>Reads the opposite way round from the other two: a product is in a
     * market's assortment unless a row withdraws it, so most rows come back
     * available with no {@code product_market} row behind them at all.
     */
    AdminPublicationPage assortmentInMarket(UUID marketId, int page, int size, String q);
}
