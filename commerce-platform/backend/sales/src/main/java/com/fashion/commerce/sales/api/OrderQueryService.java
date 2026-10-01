package com.fashion.commerce.sales.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderQueryService {

    /**
     * A signed-in customer's own order.
     *
     * <p>Ownership is part of the lookup rather than a check afterwards, so
     * another customer's order number is indistinguishable from one that does
     * not exist. Order numbers are sequential and therefore guessable, which is
     * exactly why this cannot be a bare lookup by number.
     */
    OrderView byNumberForCustomer(String orderNumber, UUID customerId);

    /** A guest's order, retrievable only with the token issued at placement. */
    OrderView byNumberForGuest(String orderNumber, String lookupToken);

    List<OrderSummary> historyFor(UUID customerId);

    /**
     * The delivered order through which this customer received this product.
     *
     * <p>Exists so reviews can be tied to a purchase. Delivered rather than
     * merely placed: an opinion of a garment nobody has held yet is not a
     * review, and an order still in transit is exactly the case a fraudulent
     * reviewer would use.
     */
    java.util.Optional<UUID> deliveredPurchaseOf(UUID customerId, UUID productId);

    /**
     * Every order in the store, newest first — the back office's view rather
     * than a customer's. Unscoped by customer, which is exactly why this is
     * not on the same method a shopper's session can reach.
     */
    AdminOrderPage findAll(int page, int size);

    /**
     * By number alone, any customer's, any status — the back office's own
     * lookup for the detail screen behind {@link #findAll}. Unlike
     * {@link #byNumberForCustomer}, ownership is deliberately not part of the
     * lookup: staff routinely need to open an order a shopper is asking about.
     */
    Optional<OrderView> byNumberForAdmin(String orderNumber);

    record OrderSummary(UUID id, String orderNumber, String status,
                        java.math.BigDecimal grandTotal, String currency,
                        java.time.Instant placedAt) {}

    /** Who placed it — a registered customer's id, or a guest's email — plus what it was worth. */
    record AdminOrderSummary(UUID id, String orderNumber, String status,
                             UUID customerId, String guestEmail,
                             java.math.BigDecimal grandTotal, String currency,
                             java.time.Instant placedAt) {}

    /** A page of {@link AdminOrderSummary}, spelled out rather than a library type the web layer would have to import. */
    record AdminOrderPage(List<AdminOrderSummary> items, long totalCount, int page, int size) {}

    /** Orders placed since a point in time, cancellations excluded — a dashboard metric, not a ledger. */
    /**
     * Revenue per currency, because a total across currencies is not a number.
     *
     * <p>Summing ₹2,999 and $35.99 into 3,034.99 says nothing true, and labelling
     * the result with either symbol makes it a lie. Until there is a reporting
     * currency and a rate to convert at, the honest answer is the list.
     */
    record CurrencyRevenue(String currency, java.math.BigDecimal revenue) {}

    record OrderStats(long orderCount, java.util.List<CurrencyRevenue> revenue) {}

    OrderStats statsSince(java.time.Instant since);

    /** How many orders are still somewhere between placed and shipped. */
    long countAwaitingFulfilment();

    record DailySales(java.time.LocalDate date, long orderCount, java.math.BigDecimal revenue) {}

    record SalesReport(List<DailySales> days, long totalOrders, java.math.BigDecimal totalRevenue) {}

    /**
     * A day-by-day breakdown between two instants (the caller resolves the
     * date range to a half-open instant window — see the implementation for
     * why that has to happen in Asia/Kolkata, not UTC). Cancellations excluded,
     * same as {@link #statsSince}.
     */
    SalesReport salesReport(java.time.Instant from, java.time.Instant to);

    record BestSeller(String sku, String productName, long quantitySold, java.math.BigDecimal revenue) {}

    /** Top SKUs by quantity sold in the window, cancellations excluded. */
    List<BestSeller> bestSellers(java.time.Instant from, java.time.Instant to, int limit);
}
