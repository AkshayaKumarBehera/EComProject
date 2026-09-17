-- Marketplace foundation only. These rows are not yet consulted by checkout,
-- pricing, inventory allocation, fulfilment, or payment capture.
--
-- A seller is a legal/commercial party; it is intentionally distinct from a
-- brand. A seller may offer many brands, and a brand may eventually be offered
-- by more than one seller.

CREATE TABLE seller (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,
    legal_name  VARCHAR(200) NOT NULL,
    country     VARCHAR(2) NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','SUSPENDED','ARCHIVED')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

-- A seller is permitted to trade only in explicitly assigned stores/markets.
CREATE TABLE seller_store (
    seller_id UUID NOT NULL REFERENCES seller(id) ON DELETE CASCADE,
    store_id  UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    PRIMARY KEY (seller_id, store_id)
);

-- An offer is the seller-specific commercial record for one sellable SKU in a
-- store. Product remains the shared catalogue/style; this table must not be
-- used to duplicate product copy, media, or taxonomy.
CREATE TABLE seller_offer (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_id     UUID NOT NULL REFERENCES seller(id),
    variant_id    UUID NOT NULL REFERENCES product_variant(id),
    store_id      UUID NOT NULL REFERENCES store(id),
    currency      VARCHAR(3) NOT NULL REFERENCES currency(code),
    list_price    NUMERIC(19,4),
    sale_price    NUMERIC(19,4) NOT NULL CHECK (sale_price >= 0),
    status        VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','PAUSED','ARCHIVED')),
    available_from TIMESTAMPTZ,
    available_to   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version   BIGINT NOT NULL DEFAULT 0,
    UNIQUE (seller_id, variant_id, store_id, currency),
    CHECK (available_to IS NULL OR available_from IS NULL OR available_to > available_from)
);
CREATE INDEX idx_seller_offer_lookup ON seller_offer (variant_id, store_id, status);

-- Settlement headers provide an auditable future boundary. Lines, commission
-- calculation, returns, taxes, invoicing and payout execution are intentionally
-- deferred until their accounting policy is agreed.
CREATE TABLE seller_settlement (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_id    UUID NOT NULL REFERENCES seller(id),
    store_id     UUID NOT NULL REFERENCES store(id),
    currency     VARCHAR(3) NOT NULL REFERENCES currency(code),
    period_start DATE NOT NULL,
    period_end   DATE NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','REVIEW','APPROVED','PAID','VOID')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version  BIGINT NOT NULL DEFAULT 0,
    CHECK (period_end >= period_start),
    UNIQUE (seller_id, store_id, currency, period_start, period_end)
);
