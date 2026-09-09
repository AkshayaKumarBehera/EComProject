package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.VerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*;

public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {

    /** Newest first: only the most recent code for an identifier is honoured. */
    List<VerificationToken> findByIdentifierAndPurposeOrderByCreatedAtDesc(
        String identifier, String purpose);

    /**
     * Increments the counter in one statement.
     *
     * <p>A statement rather than dirty-checking an entity, because this runs in
     * its own transaction: loading and saving an entity across that boundary
     * would risk writing back a stale copy of the whole row.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update VerificationToken t set t.failedAttempts = t.failedAttempts + 1 where t.id = :id")
    int incrementFailedAttempts(@Param("id") UUID id);

    /** Powers the request cooldown that stops OTP flooding. */
    long countByIdentifierAndPurposeAndCreatedAtAfter(
        String identifier, String purpose, Instant since);
}
