package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.shared.outbox.OutboxBatcher;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Announces that what can be bought has changed.
 *
 * <p>Against the product, like every other catalogue projection event, because
 * a search document is per product and "in stock" on a listing tile means any
 * SKU of the style is buyable.
 *
 * <p>Deliberately <em>not</em> emitted for reservations. Every checkout reserves
 * and every abandoned one releases, so announcing those would put a change event
 * on the outbox for each cart in the system and reindex the whole catalogue on a
 * busy afternoon. Reservations move availability temporarily; receipts, counts
 * and safety-stock changes move it durably, and only the durable ones are worth
 * telling a projection about.
 */
@Component
public class InventoryEvents {

    public static final String AGGREGATE = "PRODUCT";

    private final OutboxBatcher batcher;

    InventoryEvents(OutboxWriter outbox) {
        this.batcher = new OutboxBatcher("Stock changes",
            (productId, productCode, reasons) -> outbox.publish(
                AGGREGATE, productId, "StockChanged", Map.of(
                    "productId", productId.toString(),
                    "productCode", productCode,
                    "reasons", String.join(",", reasons))));
    }

    public void stockChanged(UUID productId, String productCode, String reason) {
        batcher.record(productId, productCode, reason);
    }
}
