package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.util.*;

public interface CustomerOrderQueryRepository extends JpaRepository<CustomerOrder, UUID> {

    Optional<CustomerOrder> findByOrderNumberAndCustomerId(String orderNumber, UUID customerId);

    /** Unscoped by owner — the back office's own lookup. */
    Optional<CustomerOrder> findByOrderNumber(String orderNumber);

    Optional<CustomerOrder> findByOrderNumberAndGuestLookupToken(String orderNumber, String token);

    List<CustomerOrder> findByCustomerIdOrderByPlacedAtDesc(UUID customerId);

    /**
     * The most recent delivered order in which this customer received this
     * product, if there is one.
     *
     * <p>Joined through the consignment rather than the order status, because
     * delivery is a property of the parcel: a split order can have one box
     * delivered and another still out, and only the delivered box entitles a
     * review.
     */
    @Query(value = """
        SELECT o.id
          FROM customer_order o
          JOIN order_entry oe ON oe.order_id = o.id
          JOIN product_variant pv ON pv.id = oe.variant_id
          JOIN consignment_entry ce ON ce.order_entry_id = oe.id
          JOIN consignment c ON c.id = ce.consignment_id
         WHERE o.customer_id = CAST(:customerId AS uuid)
           AND pv.product_id = CAST(:productId AS uuid)
           AND c.delivered_at IS NOT NULL
         ORDER BY c.delivered_at DESC
         LIMIT 1
        """, nativeQuery = true)
    Optional<UUID> deliveredPurchaseOf(@Param("customerId") UUID customerId,
                                       @Param("productId") UUID productId);

    /**
     * {@code [0]} is the currency, {@code [1]} the order count, {@code [2]} the
     * revenue — a plain row rather than a projection interface, matching
     * {@code StockLevelRepository}'s own native-query convention elsewhere.
     *
     * <p>Grouped by currency rather than summed across them. One number for
     * ₹2,999 and $35.99 together is not a smaller truth, it is a false one, and
     * whichever symbol got put in front of it would make it worse.
     */
    @Query(value = """
        SELECT currency, count(*), COALESCE(SUM(grand_total), 0)
          FROM customer_order
         WHERE placed_at >= :since AND status <> 'CANCELLED'
         GROUP BY currency
         ORDER BY COALESCE(SUM(grand_total), 0) DESC, currency
        """, nativeQuery = true)
    List<Object[]> orderStatsSince(@Param("since") java.time.Instant since);

    /** Placed but not yet shipped, delivered, completed or cancelled. */
    @Query(value = """
        SELECT count(*)
          FROM fulfilment_process
         WHERE current_state NOT IN ('SHIPPED', 'DELIVERED', 'COMPLETED', 'CANCELLED')
        """, nativeQuery = true)
    long countAwaitingFulfilment();

    /**
     * One row per calendar day in Asia/Kolkata — every store on this platform
     * defaults to it, and a "day" for a sales report has to mean the day a
     * shopper in India experienced, not a UTC slice that splits their evening
     * orders into tomorrow's bucket. {@code [0]} the day, {@code [1]} the
     * count, {@code [2]} the revenue.
     */
    @Query(value = """
        SELECT date_trunc('day', placed_at AT TIME ZONE 'Asia/Kolkata') AS day,
               count(*), COALESCE(SUM(grand_total), 0)
          FROM customer_order
         WHERE placed_at >= :from AND placed_at < :to AND status <> 'CANCELLED'
         GROUP BY day
         ORDER BY day
        """, nativeQuery = true)
    List<Object[]> dailySales(@Param("from") java.time.Instant from, @Param("to") java.time.Instant to);

    /**
     * Ranked by quantity sold. {@code sku}/{@code productName} are the
     * order-time snapshots on {@code order_entry}, so a since-deleted or
     * renamed product still reports correctly for the period it actually sold in.
     */
    @Query(value = """
        SELECT oe.sku, oe.product_name, SUM(oe.quantity), SUM(oe.line_total)
          FROM order_entry oe
          JOIN customer_order o ON o.id = oe.order_id
         WHERE o.placed_at >= :from AND o.placed_at < :to AND o.status <> 'CANCELLED'
         GROUP BY oe.sku, oe.product_name
         ORDER BY SUM(oe.quantity) DESC
         LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> bestSellers(@Param("from") java.time.Instant from, @Param("to") java.time.Instant to,
                               @Param("limit") int limit);
}
