package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.FulfilmentProcess;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface FulfilmentProcessRepository extends JpaRepository<FulfilmentProcess, UUID> {

    Optional<FulfilmentProcess> findByOrderId(UUID orderId);

    /**
     * Locked for the duration of a transition, so two signals arriving together
     * cannot both read the same current state and both apply.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from FulfilmentProcess p where p.id = :id")
    Optional<FulfilmentProcess> findForUpdate(@Param("id") UUID id);
}
