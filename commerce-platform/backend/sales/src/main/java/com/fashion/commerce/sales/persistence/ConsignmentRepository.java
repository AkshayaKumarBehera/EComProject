package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.Consignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Consignments are normally reached through their order — the aggregate root
 * — and this repository exists for the one case that cannot: a partner
 * callback arrives naming the parcel, not the order, because the parcel
 * reference is all we ever sent them.
 */
public interface ConsignmentRepository extends JpaRepository<Consignment, UUID> {

    Optional<Consignment> findByCode(String code);
}
