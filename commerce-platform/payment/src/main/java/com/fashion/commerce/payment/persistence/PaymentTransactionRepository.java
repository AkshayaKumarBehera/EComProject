package com.fashion.commerce.payment.persistence;

import com.fashion.commerce.payment.domain.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    List<PaymentTransaction> findByOrderIdOrderByCreatedAtDesc(UUID orderId);

    /**
     * Resolves a transaction from a gateway reference we ourselves recorded.
     *
     * <p>Used by the webhook rather than trusting a reference the callback
     * echoes back: the Razorpay order id was written to the ledger when the
     * order was created, so this matches against our own data.
     */
    @Query("select distinct t from PaymentTransaction t join t.entries e "
         + "where e.gatewayReference = :reference")
    List<PaymentTransaction> findByGatewayReference(@Param("reference") String reference);
}
