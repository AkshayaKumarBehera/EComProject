package com.fashion.commerce.sales.domain;

import java.math.BigDecimal;

/**
 * Turns a cart's contents into money, in explicit ordered stages.
 *
 * <pre>
 *   item validation → price → tax → subtotal → delivery → promotion → grand total
 * </pre>
 *
 * <p>Extracted from {@code DefaultCartService}, which had grown to 571 lines with
 * every one of those steps inlined in a single method. The cost of that shape was
 * not aesthetic: each time a new dimension arrived — a market, a currency, a
 * destination — it was threaded through the same method, and the only way to test
 * "does delivery follow the subtotal" was to build a cart and read the total.
 *
 * <p>Stages are separate collaborators rather than private methods so each can be
 * tested for what it alone decides, and so a stage that needs a new input takes it
 * in its own signature instead of widening one that everything else shares.
 *
 * <h2>Order is behaviour, not arrangement</h2>
 *
 * Delivery is quoted against the subtotal, so it follows pricing. Promotions are
 * evaluated against both, so they follow delivery — a free-delivery voucher can
 * only zero a cost that has already been quoted. Moving a stage changes what
 * customers are charged.
 */
interface CartCalculationService {

    /**
     * Prices every line and totals the cart, writing the result onto the entries
     * and the cart itself.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 422 when a line
     *         cannot be priced in this cart's market — a cart carrying an item
     *         with no price is not a cart anyone can check out.
     */
    CalculatedTotals calculate(Cart cart);

    /** What the pipeline concluded. Mirrors the columns it is written to. */
    record CalculatedTotals(BigDecimal subtotal, BigDecimal discountTotal, BigDecimal taxTotal,
                            BigDecimal deliveryCost, BigDecimal codSurcharge) {}
}
