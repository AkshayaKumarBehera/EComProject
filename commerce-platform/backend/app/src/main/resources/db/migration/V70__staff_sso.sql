-- Single sign-on for staff through an external OpenID Connect provider (Okta).
--
-- Two tables, with different jobs:
--
--   staff_identity  who the provider says this operator is, bound once.
--   sso_login       one in-flight sign-in, from the redirect out to the ticket
--                   handed back to the Backoffice.
--
-- Password sign-in is untouched: it remains the fallback, and nothing here
-- changes staff_user.

-- An operator's identity at a provider, bound the first time they sign in.
--
-- Matched by (provider, subject) from then on, NOT by email. A provider's email
-- can be changed or recycled to a different person; the subject cannot. Binding
-- on the first sign-in means a later email change at the provider cannot hand
-- someone else this operator's account.
CREATE TABLE staff_identity (
    provider       VARCHAR(40)  NOT NULL,
    subject        VARCHAR(255) NOT NULL,
    staff_user_id  UUID         NOT NULL REFERENCES staff_user(id) ON DELETE CASCADE,
    email_at_link  VARCHAR(320) NOT NULL,
    linked_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at  TIMESTAMPTZ,
    PRIMARY KEY (provider, subject)
);

-- One identity per operator per provider: a second subject for the same operator
-- is refused (an admin unlinks the first), never silently added.
CREATE UNIQUE INDEX uq_staff_identity_operator ON staff_identity (staff_user_id, provider);

-- One sign-in attempt.
--
-- Secrets are stored as hashes wherever the value only ever needs comparing:
-- the state in the redirect, the browser-binding cookie and the one-time ticket.
-- The PKCE verifier and nonce have to be read back to be used, so they are kept
-- as they are, for the minutes the attempt lives, and the whole row is deleted
-- soon after.
CREATE TABLE sso_login (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    provider       VARCHAR(40)  NOT NULL,
    state_hash     CHAR(64)     NOT NULL UNIQUE,
    binding_hash   CHAR(64)     NOT NULL,
    nonce          VARCHAR(64)  NOT NULL,
    code_verifier  VARCHAR(128) NOT NULL,
    -- STARTED       redirected to the provider
    -- EXCHANGING    callback received; the code is being redeemed (single claim)
    -- AUTHENTICATED provider vouched for a staff member; ticket issued
    -- COMPLETED     ticket redeemed for a session
    -- FAILED        refused, with nothing issued
    status         VARCHAR(20)  NOT NULL DEFAULT 'STARTED'
        CHECK (status IN ('STARTED','EXCHANGING','AUTHENTICATED','COMPLETED','FAILED')),
    staff_user_id  UUID         REFERENCES staff_user(id) ON DELETE CASCADE,
    ticket_hash    CHAR(64)     UNIQUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at     TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_sso_login_expiry ON sso_login (expires_at);
