package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.shared.outbox.OutboxBatcher;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Announces that something's price changed.
 *
 * <p>Emitted against the <em>product</em>, not the price row, because that is
 * the thing a consumer holds a projection of. A search index stores one document
 * per product with a price range on it; told "price row 7f3a changed" it has no
 * way to find the document, and would have to keep its own map of rows to
 * products — a second index that can itself go stale.
 *
 * <p>Coalesced per transaction for the same reason as catalogue changes, and it
 * matters more here: repricing a style writes one row per SKU, so a fifteen-size
 * kurta would otherwise announce itself fifteen times for one act.
 */
@Component
public class PricingEvents {

    public static final String AGGREGATE = "PRODUCT";

    private final OutboxBatcher batcher;

    PricingEvents(OutboxWriter outbox) {
        this.batcher = new OutboxBatcher("Price changes",
            (productId, productCode, reasons) -> outbox.publish(
                AGGREGATE, productId, "PriceChanged", Map.of(
                    "productId", productId.toString(),
                    "productCode", productCode,
                    "reasons", String.join(",", reasons))));
    }

    /**
     * @param reason what happened — {@code priced}, {@code repriced} or
     *               {@code withdrawn}. Enough to answer "why did this product
     *               reindex" without opening the row.
     */
    public void priceChanged(UUID productId, String productCode, String reason) {
        batcher.record(productId, productCode, reason);
    }
}
