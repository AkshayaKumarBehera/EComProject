package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.ReturnRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, UUID> {

    Optional<ReturnRequest> findByCode(String code);

    List<ReturnRequest> findByOrderIdOrderByCreatedAtDesc(UUID orderId);

    List<ReturnRequest> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);

    long countByStatus(String status);

    /**
     * How many units of each order line are already spoken for by other returns.
     *
     * <p>Counts everything not yet rejected or cancelled, including requests
     * still in transit: a customer who has already sent two of three back must
     * not be able to raise a third return for two more while the first is on a
     * courier's van.
     */
    @Query(value = """
        SELECT re.order_entry_id AS entry_id, COALESCE(SUM(re.quantity), 0) AS taken
          FROM return_entry re
          JOIN return_request rr ON rr.id = re.return_request_id
         WHERE rr.order_id = CAST(:orderId AS uuid)
           AND rr.status NOT IN ('REJECTED','CANCELLED')
         GROUP BY re.order_entry_id
        """, nativeQuery = true)
    List<Object[]> quantitiesAlreadyReturned(@Param("orderId") UUID orderId);
}
