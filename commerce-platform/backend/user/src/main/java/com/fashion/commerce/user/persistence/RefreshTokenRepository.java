package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findByCustomerIdOrderByIssuedAtDesc(UUID customerId);

    /** Revokes an entire rotation family in one statement — the replay response. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update RefreshToken t
           set t.revokedAt = :now, t.revokedReason = :reason
         where t.familyId = :familyId and t.revokedAt is null
        """)
    int revokeFamily(@Param("familyId") UUID familyId,
                     @Param("reason") String reason,
                     @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update RefreshToken t
           set t.revokedAt = :now, t.revokedReason = :reason
         where t.customerId = :customerId and t.revokedAt is null
        """)
    int revokeAllForCustomer(@Param("customerId") UUID customerId,
                             @Param("reason") String reason,
                             @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update RefreshToken t
           set t.revokedAt = :now, t.revokedReason = :reason
         where t.staffUserId = :staffUserId and t.revokedAt is null
        """)
    /** The staff equivalent of {@link #revokeAllForCustomer} — "sign out everywhere". */
    int revokeAllForStaff(@Param("staffUserId") UUID staffUserId,
                          @Param("reason") String reason,
                          @Param("now") Instant now);
}
