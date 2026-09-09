package com.fashion.commerce.inventory.persistence;

import com.fashion.commerce.inventory.domain.StockReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

    @Query("select r from StockReservation r where r.status = 'HELD' and r.expiresAt < :now")
    List<StockReservation> findExpired(@Param("now") Instant now);

    List<StockReservation> findByReferenceTypeAndReferenceId(String referenceType, UUID referenceId);

    /** Backs the invariant test: reserved must equal the sum of active reservations. */
    @Query("""
        select coalesce(sum(r.quantity), 0) from StockReservation r
         where r.stockLevelId = :stockLevelId and r.status in ('HELD','CONFIRMED')
        """)
    int sumActive(@Param("stockLevelId") UUID stockLevelId);
}
