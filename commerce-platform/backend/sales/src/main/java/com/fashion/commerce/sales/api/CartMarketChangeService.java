package com.fashion.commerce.sales.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Moves a cart from one market to another, and says what that cost.
 *
 * <p>A cart is priced, stocked and discounted against one market. Switching
 * market invalidates all three at once: the price may differ, the product may
 * not be sold there, and the stock may sit in warehouses that market does not
 * source from. Reusing the cart unchanged would let a shopper carry an Indian
 * price to a UK checkout.
 *
 * <h2>Nothing is silently dropped</h2>
 *
 * The one behaviour this type exists to guarantee. A line that cannot survive
 * the move is <em>flagged</em>, not deleted, and returned in the result for the
 * customer to see. A cart that quietly loses items is worse than one that
 * refuses to move: the shopper reaches checkout believing they are buying
 * something that is no longer there, and nothing told them otherwise.
 *
 * <p>Repricing is equally non-negotiable. Carrying a price across a market
 * boundary is the failure that ends with a customer charged an amount nobody
 * configured for where they are buying.
 */
public interface CartMarketChangeService {

    /** What happened to one line. */
    enum LineOutcome {
        /** Unchanged: available here, same price. */
        KEPT,
        /** Available, but at a different figure in this market. */
        REPRICED,
        /** Not sold in this market — withdrawn assortment. */
        UNAVAILABLE,
        /** Sold here, but this market cannot source enough of it. */
        OUT_OF_STOCK
    }

    /**
     * @param previousAmount the line's price before the move, so the customer can
     *                       be shown what changed rather than only what it is now
     */
    record LineChange(UUID cartEntryId, UUID variantId, String sku, LineOutcome outcome,
                      BigDecimal previousAmount, BigDecimal newAmount, int availableQuantity) {}

    /**
     * The result of a move.
     *
     * @param requiresConfirmation true when at least one line changed in a way
     *        the shopper should see before continuing. A move that changed
     *        nothing needs no interruption; one that repriced or removed
     *        something does, and deciding that here keeps the storefront from
     *        having to infer it from the line list.
     */
    record MarketChangeResult(UUID cartId, String fromMarketCode, String toMarketCode,
                              String fromCurrency, String toCurrency,
                              List<LineChange> changes, boolean requiresConfirmation) {

        public List<LineChange> problems() {
            return changes.stream()
                .filter(c -> c.outcome() == LineOutcome.UNAVAILABLE
                          || c.outcome() == LineOutcome.OUT_OF_STOCK)
                .toList();
        }
    }

    /**
     * Revalidates and reprices a cart into a new market.
     *
     * <p>Does not remove anything. The caller decides what to do with the
     * problem lines, because "drop them and continue" and "let the customer
     * choose" are different products, not different implementations.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if the cart
     *         does not exist, 422 if the target market is not one this cart's
     *         website serves — a cart must never be moved somewhere its own
     *         website cannot sell.
     */
    MarketChangeResult changeMarket(UUID cartId, UUID websiteMarketId);

    /**
     * Revalidates under the selected country and currency as well as the market.
     * Both may change inside one WebsiteMarket, so market id alone is not a
     * complete cart-pricing context.
     */
    MarketChangeResult changeMarket(UUID cartId, UUID websiteMarketId,
                                    String country, String currency);

    /**
     * Whether this cart was priced in a different market than the one supplied.
     *
     * <p>Cheap enough to call on every checkout entry: the alternative is
     * discovering the mismatch when the money is already being taken.
     */
    boolean needsMarketChange(UUID cartId, UUID websiteMarketId);
}
