-- ============================================================================
-- V18 — Store-to-merchant-account routing becomes a priority list.
--
-- V8 gave a store exactly one merchant account. That was enough while a
-- single domestic aggregator handled every payment, but PaymentGatewayRegistry
-- now lets more than one gateway run at once, and a store legitimately needs
-- more than one route: a UPI/netbanking account for India traffic, a
-- cards-and-wallets account for cross-border cards, or simply a second
-- account to fail over to when the primary aggregator is unreachable.
--
-- store_merchant_account replaces the single FK with an ordered candidate
-- list per store. priority decides trial order (lowest first, tried until one
-- returns something other than a gateway-side ERROR — a customer decline is
-- never retried against a different account, since it is the card that was
-- declined, not the gateway). method_types narrows a candidate to specific
-- payment methods (NULL = eligible for any method), so a UPI-only domestic
-- account is never offered for an international card payment it cannot
-- actually process, and a worldwide-capable account can be scoped to just the
-- methods a domestic one doesn't cover.
-- ============================================================================

CREATE TABLE store_merchant_account (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id            UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    merchant_account_id UUID NOT NULL REFERENCES merchant_account(id),

    priority            SMALLINT NOT NULL DEFAULT 0,

    -- e.g. '{UPI,NETBANKING}'. NULL means this account is a candidate for
    -- every payment method the store accepts.
    method_types        TEXT[],

    active              BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (store_id, merchant_account_id)
);

CREATE INDEX idx_store_merchant_account_routing
    ON store_merchant_account (store_id, priority);

-- Every store that had a single account keeps exactly the same behaviour: one
-- candidate, priority 0, eligible for any method.
INSERT INTO store_merchant_account (store_id, merchant_account_id, priority)
SELECT id, merchant_account_id, 0 FROM store WHERE merchant_account_id IS NOT NULL;

ALTER TABLE store DROP COLUMN merchant_account_id;
