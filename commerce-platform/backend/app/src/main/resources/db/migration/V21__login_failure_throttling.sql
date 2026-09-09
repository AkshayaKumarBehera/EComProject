-- ============================================================================
-- Login brute-force throttling.
--
-- Neither password login path had any limit on repeated wrong guesses before
-- this: OtpIssuer already enforces a cooldown and an attempt cap on one-time
-- codes (see its own class comment on why that had to be centralised), but a
-- password is guessable indefinitely with no equivalent. Staff passwords are
-- the higher-value target — ADMIN can do "everything, including managing
-- other operators" — so this closes the same class of gap for both principals
-- with one mechanism, the way OtpIssuer already argues a security property
-- like this should be centralised rather than reimplemented per flow.
--
-- Only failures are recorded — a success needs no row here, and this table
-- has no reason to grow on the happy path. Counted by identifier and
-- principal type together: a customer and a staff account that happen to
-- share an email address (support staff, for instance) are throttled
-- independently, since one is not evidence against the other.
-- ============================================================================

CREATE TABLE login_failure (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    identifier VARCHAR(320) NOT NULL,
    principal  VARCHAR(20) NOT NULL CHECK (principal IN ('STAFF', 'CUSTOMER')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_login_failure_lookup ON login_failure (identifier, principal, created_at DESC);
