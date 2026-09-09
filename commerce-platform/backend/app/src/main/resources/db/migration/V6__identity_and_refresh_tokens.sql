-- ============================================================================
-- V6 — Identity: phone as the primary login, and revocable refresh tokens.
--
-- Two decisions are encoded here.
--
-- 1. Phone is the primary login identifier, so it needs the same uniqueness
--    guarantee email already has. Without it, "log in with this phone number"
--    has no single answer.
--
-- 2. Access tokens are stateless JWTs, which cannot be revoked once issued.
--    Refresh tokens therefore live in the database, are rotated on every use,
--    and carry a family id so that replay of an already-rotated token can revoke
--    every descendant at once. That is the standard defence against a stolen
--    refresh token, and it is only possible if the server keeps state.
-- ============================================================================

-- Registered customers log in by phone, so it must resolve to exactly one
-- account. Guests may repeat a number, exactly as they may repeat an email.
CREATE UNIQUE INDEX uq_customer_phone_registered
    ON customer (phone)
    WHERE customer_type = 'REGISTERED' AND phone IS NOT NULL;

ALTER TABLE customer
    -- Verified separately: a customer can register by phone and add an email
    -- later, or the reverse. Only a verified channel may be used to reset a
    -- password, otherwise an unverified email is an account-takeover route.
    ADD COLUMN phone_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN last_login_at  TIMESTAMPTZ;

-- OTP and reset-token lookups are by (identifier, purpose) and must be fast:
-- the request path checks for an existing unexpired token to enforce cooldown.
CREATE INDEX idx_verification_token_lookup
    ON verification_token (identifier, purpose, created_at DESC);

CREATE TABLE refresh_token (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id    UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,

    -- All tokens descended from one login share a family. Detecting replay of a
    -- rotated token revokes the family rather than the single token, because the
    -- attacker and the legitimate user are indistinguishable at that point and
    -- forcing both to log in again is the only safe response.
    family_id      UUID NOT NULL,

    -- SHA-256 of the token. High-entropy secret, so a fast hash is appropriate
    -- here — unlike a 6-digit OTP, which needs a slow one.
    token_hash     VARCHAR(64) NOT NULL UNIQUE,

    issued_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at     TIMESTAMPTZ NOT NULL,
    -- Set when exchanged. A rotated token presented again is a replay.
    rotated_at     TIMESTAMPTZ,
    revoked_at     TIMESTAMPTZ,
    revoked_reason VARCHAR(60)
        CHECK (revoked_reason IS NULL OR revoked_reason IN
               ('LOGOUT','LOGOUT_ALL','REPLAY_DETECTED','PASSWORD_CHANGED','ADMIN')),

    -- Context for the "your active sessions" screen and for incident forensics.
    user_agent     VARCHAR(200),
    ip_address     VARCHAR(45)
);

CREATE INDEX idx_refresh_token_customer ON refresh_token (customer_id, issued_at DESC);
CREATE INDEX idx_refresh_token_family   ON refresh_token (family_id);
-- The sweeper's query: expired or long-revoked rows are deleted on a schedule.
CREATE INDEX idx_refresh_token_expiry   ON refresh_token (expires_at);
