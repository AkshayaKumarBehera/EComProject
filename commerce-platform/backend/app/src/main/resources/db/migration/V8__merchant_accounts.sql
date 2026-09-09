-- ============================================================================
-- V8 — Merchant accounts, and freezing one onto each payment.
--
-- Each brand settles to its own bank account, so each has its own merchant id
-- with the payment aggregator. A refund must be issued from the account that
-- received the money — no other account has it — which means the transaction has
-- to record which merchant account authorised it, at the time it authorised it.
--
-- Re-resolving the merchant from store configuration at refund time would work
-- until the configuration changed, and would then try to return funds from an
-- account that never received them. That failure surfaces in reconciliation
-- weeks later rather than at the point of the mistake.
-- ============================================================================

CREATE TABLE merchant_account (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    legal_entity_id UUID NOT NULL REFERENCES legal_entity(id) ON DELETE CASCADE,

    -- A brand may hold accounts at more than one aggregator: the second PSP
    -- exists for success-rate routing and failover, not just as a replacement.
    gateway         VARCHAR(40) NOT NULL,
    merchant_id     VARCHAR(120) NOT NULL,

    -- Webhook signatures are verified per merchant account, so the secret is
    -- stored as a reference into the secret manager, never as the secret itself.
    webhook_secret_ref VARCHAR(200),

    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version     BIGINT NOT NULL DEFAULT 0,
    UNIQUE (gateway, merchant_id)
);

-- Which account a store transacts through. Per store rather than per entity,
-- because a single entity can run several storefronts.
ALTER TABLE store
    ADD COLUMN merchant_account_id UUID REFERENCES merchant_account(id);

-- The frozen record: this payment went through this account, whatever the
-- configuration says tomorrow.
ALTER TABLE payment_transaction
    ADD COLUMN merchant_account_id UUID REFERENCES merchant_account(id);

CREATE INDEX idx_payment_transaction_order ON payment_transaction (order_id, created_at DESC);
CREATE INDEX idx_merchant_account_entity   ON merchant_account (legal_entity_id);

-- The webhook lands against a merchant account so the right signing secret is
-- selected before verification, rather than trying each configured secret.
ALTER TABLE webhook_event
    ADD COLUMN merchant_account_id UUID REFERENCES merchant_account(id);
