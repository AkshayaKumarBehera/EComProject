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
     * {@code [0]} is the count, {@code [1]} the revenue — a plain row rather
     * than a projection interface, matching {@code StockLevelRepository}'s own
     * native-query convention elsewhere in this codebase.
     */
    @Query(value = """
        SELECT count(*), COALESCE(SUM(grand_total), 0)
          FROM customer_order
         WHERE placed_at >= :since AND status <> 'CANCELLED'
        """, nativeQuery = true)
    List<Object[]> orderStatsSince(@Param("since") java.time.Instant since);

    /** Placed but not yet shipped, delivered, completed or cancelled. */
    @Query(value = """
        SELECT count(*)
          FROM fulfilment_process
         WHERE current_state NOT IN ('SHIPPED', 'DELIVERED', 'COMPLETED', 'CANCELLED')
        """, nativeQuery = true)
    long countAwaitingFulfilment();
}
