package com.fashion.commerce.sales.api;

import java.util.List;
import java.util.UUID;

/** What a customer or an agent supplies when moving a return along. */
public final class ReturnCommands {

    /** One line the customer wants to send back. */
    public record Line(UUID orderEntryId, int quantity) {}

    /**
     * @param refundDestination ORIGINAL_INSTRUMENT for prepaid. A cash-on-delivery
     *                          order has nothing to reverse, so it must name
     *                          BANK_TRANSFER or STORE_CREDIT here rather than
     *                          discovering the problem at refund time.
     */
    public record Request(String orderNumber, List<Line> lines, String reason,
                          String comment, String refundDestination) {}

    /** Per-line inspection results, keyed by return entry. */
    public record Inspection(UUID returnEntryId, boolean passed, String note) {}

    private ReturnCommands() {}
}
