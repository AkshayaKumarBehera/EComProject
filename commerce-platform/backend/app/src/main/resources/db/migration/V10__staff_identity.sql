-- ============================================================================
-- Staff identity.
--
-- Deliberately NOT rows in `customer`. A staff account and a shopper account
-- have different lifecycles, different credentials (password versus SMS OTP),
-- and different consequences when one is compromised. Sharing a table means one
-- SQL mistake turns a shopper into an administrator, and it makes "list every
-- account that can change a price" a query with a WHERE clause instead of a
-- table.
-- ============================================================================

CREATE TABLE staff_user (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100),
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                  CHECK (status IN ('ACTIVE','SUSPENDED','CLOSED')),
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version   BIGINT NOT NULL DEFAULT 0
);

COMMENT ON TABLE staff_user IS
    'Back-office operators. Separate from customer by design, not by accident.';

-- A separate table rather than a column, because roles are genuinely many per
-- person: a small team has one operator who merchandises AND handles service.
CREATE TABLE staff_role (
    staff_user_id UUID NOT NULL REFERENCES staff_user(id) ON DELETE CASCADE,
    role          VARCHAR(40) NOT NULL
                  CHECK (role IN ('ADMIN','MERCHANDISER','INVENTORY','CUSTOMER_SERVICE')),
    granted_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (staff_user_id, role)
);

-- ---------------------------------------------------------------- audit trail
-- Price and stock changes are the ones that get disputed weeks later, and
-- "who set this to 499" is not answerable from the row itself: price_row records
-- the price, not the hand. Append-only, and never deleted with the operator —
-- the trail outlives employment, which is the whole point.
CREATE TABLE staff_audit (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_user_id UUID REFERENCES staff_user(id) ON DELETE SET NULL,
    staff_email   VARCHAR(320) NOT NULL,
    action        VARCHAR(60)  NOT NULL,
    entity_type   VARCHAR(60)  NOT NULL,
    entity_id     VARCHAR(120),
    detail        JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON COLUMN staff_audit.staff_email IS
    'Copied at write time so the trail still names someone after the account is deleted.';

CREATE INDEX idx_staff_audit_actor  ON staff_audit (staff_user_id, created_at DESC);
CREATE INDEX idx_staff_audit_entity ON staff_audit (entity_type, entity_id, created_at DESC);

-- ------------------------------------------------- sessions for both principals
-- Refresh-token rotation with replay detection is the most security-sensitive
-- code in the system. Staff tokens can change prices, so they need it MORE than
-- shopper tokens do — and a second copy of that logic is how one of the two
-- quietly stops revoking families. So the existing table is widened to hold
-- either principal, using the same exclusive-arc pattern price_row already uses.
ALTER TABLE refresh_token ALTER COLUMN customer_id DROP NOT NULL;
ALTER TABLE refresh_token
    ADD COLUMN staff_user_id UUID REFERENCES staff_user(id) ON DELETE CASCADE;
ALTER TABLE refresh_token
    ADD CONSTRAINT refresh_token_principal_check
    CHECK (num_nonnulls(customer_id, staff_user_id) = 1);

CREATE INDEX idx_refresh_token_staff ON refresh_token (staff_user_id, issued_at DESC);
