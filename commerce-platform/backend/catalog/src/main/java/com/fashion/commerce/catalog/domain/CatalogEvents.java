package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.outbox.OutboxBatcher;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Announces catalogue changes to anything that keeps a copy of the catalogue.
 *
 * <p>A search index, a recommendation service or a partner feed all hold a
 * projection of this data, and every one of them goes stale silently. Writing
 * the change and the announcement in one transaction is what makes "a
 * merchandiser swears the product is live but search cannot find it" impossible
 * rather than merely uncommon.
 *
 * <p>{@code ProductChanged} carries an identifier and a reason, not the new
 * state. The consumer re-reads the product when it handles the event, which
 * makes it idempotent and order-insensitive for free — and the outbox is
 * at-least-once with no ordering guarantee across aggregates, so both properties
 * are needed rather than nice to have. Shipping the new state instead would mean
 * an indexer applying partial updates in whatever order they arrived, which is
 * how an index ends up with last week's price.
 *
 * <p>The reason is carried anyway because it costs nothing and turns "why did
 * this product reindex 40 times last night" from an investigation into a query.
 */
@Component
public class CatalogEvents {

    public static final String AGGREGATE = "PRODUCT";

    private final OutboxWriter outbox;
    private final OutboxBatcher batcher;

    CatalogEvents(OutboxWriter outbox) {
        this.outbox = outbox;
        this.batcher = new OutboxBatcher("Catalogue changes",
            (productId, productCode, reasons) -> emit(productId, "ProductChanged", Map.of(
                "productId", productId.toString(),
                "productCode", productCode,
                "reasons", String.join(",", reasons))));
    }

    /**
     * The product's content changed — copy, attributes, media, categories or
     * lifecycle. Consumers re-read it. Coalesced per transaction, so one edit
     * produces one announcement however many fields it touched.
     */
    public void changed(UUID productId, String productCode, String reason) {
        batcher.record(productId, productCode, reason);
    }

    /**
     * The product became visible in a store.
     *
     * <p>Distinct from {@link #changed} because it is the event that decides
     * whether a product belongs in a store's index at all, and it names the
     * store — which {@code ProductChanged} deliberately does not, since a
     * content edit affects every store at once.
     */
    public void published(UUID productId, String productCode, UUID storeId, String storeCode) {
        emit(productId, "ProductPublished", Map.of(
            "productId", productId.toString(),
            "productCode", productCode,
            "storeId", storeId.toString(),
            "storeCode", storeCode));
    }

    /**
     * The product left a store.
     *
     * <p>Its own event rather than a {@code changed} with a reason: the consumer
     * has to delete rather than re-read, and a re-read would find a perfectly
     * healthy ACTIVE product and leave it in the index.
     */
    public void unpublished(UUID productId, String productCode, UUID storeId, String storeCode) {
        emit(productId, "ProductUnpublished", Map.of(
            "productId", productId.toString(),
            "productCode", productCode,
            "storeId", storeId.toString(),
            "storeCode", storeCode));
    }

    /** {@link #published}'s own reasoning, one level down at the Website. */
    public void publishedToWebsite(UUID productId, String productCode, UUID websiteId) {
        emit(productId, "ProductPublishedToWebsite", Map.of(
            "productId", productId.toString(),
            "productCode", productCode,
            "websiteId", websiteId.toString()));
    }

    public void unpublishedFromWebsite(UUID productId, String productCode, UUID websiteId) {
        emit(productId, "ProductUnpublishedFromWebsite", Map.of(
            "productId", productId.toString(),
            "productCode", productCode,
            "websiteId", websiteId.toString()));
    }

    /**
     * Withdrawn from one market's assortment.
     *
     * <p>Named for the subtraction it is. The store and website equivalents
     * announce a publication; this announces a removal, and the search index
     * has to drop the product from that market's projections rather than add it
     * to them.
     */
    public void withdrawnFromMarket(UUID productId, String productCode, UUID marketId) {
        emit(productId, "ProductWithdrawnFromMarket", Map.of(
            "productId", productId.toString(),
            "productCode", productCode,
            "marketId", marketId.toString()));
    }

    public void restoredToMarket(UUID productId, String productCode, UUID marketId) {
        emit(productId, "ProductRestoredToMarket", Map.of(
            "productId", productId.toString(),
            "productCode", productCode,
            "marketId", marketId.toString()));
    }

    private void emit(UUID productId, String eventType, Map<String, String> payload) {
        outbox.publish(AGGREGATE, productId, eventType, payload);
    }
}
