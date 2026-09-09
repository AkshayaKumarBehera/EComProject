package com.fashion.commerce.billing.persistence;

import com.fashion.commerce.billing.domain.CreditNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CreditNoteRepository extends JpaRepository<CreditNote, UUID> {

    Optional<CreditNote> findByReturnRequestId(UUID returnRequestId);
}
