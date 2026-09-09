package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.persistence.RefreshTokenRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Issues, rotates and revokes refresh tokens.
 *
 * <p>Rotation-with-replay-detection: every exchange invalidates the presented
 * token and issues a successor in the same family. If a token that has already
 * been rotated turns up again, either the legitimate client retried or a stolen
 * copy is being used — and the two cannot be told apart. The safe response is to
 * revoke the whole family, forcing a fresh login.
 */
@Service
public class RefreshTokenService {

    private final RefreshTokenRepository tokens;
    private final OneTimeCodes codes;
    private final UserProperties properties;
    private final SecurityStateWriter securityState;

    RefreshTokenService(RefreshTokenRepository tokens, OneTimeCodes codes,
                        UserProperties properties, SecurityStateWriter securityState) {
        this.securityState = securityState;
        this.tokens = tokens;
        this.codes = codes;
        this.properties = properties;
    }

    /** Starts a new family — one per login. */
    @Transactional
    public String issueNewFamily(UUID customerId) {
        return issueInFamily(customerId, UUID.randomUUID());
    }

    @Transactional
    public String issueInFamily(UUID customerId, UUID familyId) {
        return persist(familyId, (hash, expiry) ->
            RefreshToken.forCustomer(customerId, familyId, hash, expiry));
    }

    /** The staff equivalent, sharing the rotation and replay machinery exactly. */
    @Transactional
    public String issueNewStaffFamily(UUID staffUserId) {
        return issueInStaffFamily(staffUserId, UUID.randomUUID());
    }

    @Transactional
    public String issueInStaffFamily(UUID staffUserId, UUID familyId) {
        return persist(familyId, (hash, expiry) ->
            RefreshToken.forStaff(staffUserId, familyId, hash, expiry));
    }

    /** Both principals share one issuing path, so both get the same expiry and hashing. */
    private String persist(UUID familyId, java.util.function.BiFunction<String, Instant, RefreshToken> build) {
        String plaintext = codes.newOpaqueToken();
        tokens.save(build.apply(codes.hashOpaqueToken(plaintext),
            Instant.now().plus(properties.refreshTokenValidity())));
        return plaintext;   // the only time it exists in plaintext
    }

    /**
     * Validates and rotates. Returns the customer and the successor token.
     *
     * @throws BusinessException on an unknown, expired, revoked or replayed token
     */
    @Transactional
    public Rotation rotate(String presented) {
        RefreshToken existing = tokens.findByTokenHash(codes.hashOpaqueToken(presented))
            .orElseThrow(() -> BusinessException.unauthorized("auth.invalid_refresh_token",
                "Refresh token is not valid"));

        if (existing.isRotated()) {
            // Own transaction: the throw below would otherwise undo the revocation
            // and leave the attacker's stolen family fully usable.
            securityState.revokeFamily(existing.getFamilyId(), "REPLAY_DETECTED");
            throw BusinessException.unauthorized("auth.refresh_token_replayed",
                "Refresh token has already been used; all sessions have been ended");
        }
        if (!existing.isUsable()) {
            throw BusinessException.unauthorized("auth.invalid_refresh_token",
                "Refresh token is no longer valid");
        }

        existing.markRotated();
        UUID principal = existing.isStaff() ? existing.getStaffUserId() : existing.getCustomerId();
        String successor = existing.isStaff()
            ? issueInStaffFamily(principal, existing.getFamilyId())
            : issueInFamily(principal, existing.getFamilyId());

        // The successor is minted for the SAME principal kind as the token
        // presented. Nothing here lets a shopper's refresh token become a staff
        // session, which is the one mistake that would matter.
        return new Rotation(principal, existing.isStaff(), successor);
    }

    @Transactional
    public void revoke(String presented, String reason) {
        tokens.findByTokenHash(codes.hashOpaqueToken(presented))
            .ifPresent(t -> t.revoke(reason));
    }

    @Transactional
    public void revokeAllForStaff(UUID staffUserId, String reason) {
        tokens.revokeAllForStaff(staffUserId, reason, Instant.now());
    }

    @Transactional
    public void revokeAll(UUID customerId, String reason) {
        tokens.revokeAllForCustomer(customerId, reason, Instant.now());
    }

    public record Rotation(UUID principalId, boolean staff, String refreshToken) {}
}
