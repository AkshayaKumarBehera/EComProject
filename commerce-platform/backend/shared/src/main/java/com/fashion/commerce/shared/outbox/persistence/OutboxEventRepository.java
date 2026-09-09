package com.fashion.commerce.shared.outbox.persistence;

import com.fashion.commerce.shared.outbox.domain.OutboxEvent;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * The dispatcher's claim query: due, unprocessed, oldest first.
     *
     * <p>{@code FOR UPDATE SKIP LOCKED} lets several dispatcher instances run
     * concurrently without processing the same event twice and without blocking
     * each other — the standard shape for a polled queue in PostgreSQL.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@jakarta.persistence.QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
        select e from OutboxEvent e
         where e.processedAt is null
           and e.nextAttemptAt <= :now
         order by e.createdAt asc
        """)
    List<OutboxEvent> claimDue(@Param("now") Instant now, Limit limit);

    List<OutboxEvent> findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc(
        String aggregateType, UUID aggregateId);
}
