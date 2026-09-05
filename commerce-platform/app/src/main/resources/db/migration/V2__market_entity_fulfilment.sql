-- ============================================================================
-- V2 — Multi-country markets, legal entities and GST registrations,
--      store opening hours, and the transactional outbox.
--
-- Arising from migration-multicountry-multistore-architecture.md and the
-- open-decisions recommendations. Much of the fulfilment model already existed
-- in V1 (warehouse with type/geo/ships_orders/pickup_enabled, store_warehouse,
-- consignment, consignment_entry), so this is the delta rather than a rebuild.
--
-- Three ideas drive everything here:
--   1. A market is the customer-facing country context; a store is a selling
--      channel within it. One website, many markets.
--   2. GST registration is per STATE, not per company. Since a dispatching
--      store determines which registration invoices the sale, the origin must
--      carry its registration.
--   3. The outbox makes multi-step workflows durable without a broker.
-- ============================================================================

-- ---------------------------------------------------------------- markets

CREATE TABLE market (
    code             VARCHAR(10) PRIMARY KEY,            -- 'IN', 'AE'
    name             VARCHAR(80) NOT NULL,
    country          VARCHAR(2) NOT NULL,
    default_currency VARCHAR(3) NOT NULL REFERENCES currency(code),
    default_locale   VARCHAR(20) NOT NULL REFERENCES locale(code),
    -- Drives which tax engine rules apply. Kept as a code rather than a boolean
    -- so a second country does not require a schema change.
    tax_regime       VARCHAR(20) NOT NULL DEFAULT 'IN_GST'
        CHECK (tax_regime IN ('IN_GST','AE_VAT','NONE')),
    -- Path segment for market-scoped URLs: /in/..., /ae/...
    url_prefix       VARCHAR(10) NOT NULL UNIQUE,
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version      BIGINT NOT NULL DEFAULT 0
);

-- ------------------------------------------------- legal entities & GST

CREATE TABLE legal_entity (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                   VARCHAR(60) NOT NULL UNIQUE,
    legal_name             VARCHAR(200) NOT NULL,
    -- India: 10-char PAN, format AAAAA9999A. Nullable so non-India entities fit.
    pan                    VARCHAR(10)
        CHECK (pan IS NULL OR pan ~ '^[A-Z]{5}[0-9]{4}[A-Z]$'),
    registered_address     VARCHAR(500),
    -- Reference into the PSP/treasury system, never an account number here.
    settlement_account_ref VARCHAR(120),
    active                 BOOLEAN NOT NULL DEFAULT TRUE,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version            BIGINT NOT NULL DEFAULT 0
);

-- One row per (entity, state). A retailer dispatching from West Bengal and
-- Odisha needs a registration in each, and each carries its own invoice series.
CREATE TABLE gst_registration (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    legal_entity_id      UUID NOT NULL REFERENCES legal_entity(id) ON DELETE CASCADE,
    -- GST state code: 2 numeric digits ('19' West Bengal, '21' Odisha).
    state_code           VARCHAR(2) NOT NULL CHECK (state_code ~ '^[0-9]{2}$'),
    state_name           VARCHAR(80) NOT NULL,
    -- GSTIN: 2 state + 10 PAN + 1 entity + 1 'Z' + 1 checksum = 15 chars.
    gstin                VARCHAR(15) NOT NULL UNIQUE
        CHECK (gstin ~ '^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]Z[0-9A-Z]$'),
    -- Invoice series is per GSTIN per financial year; this is its prefix.
    invoice_series_prefix VARCHAR(20) NOT NULL,
    active               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version          BIGINT NOT NULL DEFAULT 0,
    UNIQUE (legal_entity_id, state_code)
);

-- The GSTIN embeds its own state code; disagreement between the two would
-- silently produce invoices under the wrong registration.
ALTER TABLE gst_registration
    ADD CONSTRAINT gst_registration_state_matches_gstin
    CHECK (substring(gstin from 1 for 2) = state_code);

-- Gap-free sequential numbering per registration per financial year. A counter
-- row rather than a PostgreSQL sequence because sequences are non-transactional:
-- a rolled-back order would burn a number, and GST invoice series must not have
-- unexplained gaps.
CREATE TABLE invoice_series_counter (
    gst_registration_id UUID NOT NULL REFERENCES gst_registration(id) ON DELETE CASCADE,
    financial_year      VARCHAR(9) NOT NULL,             -- '2026-27'
    last_number         BIGINT NOT NULL DEFAULT 0,
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (gst_registration_id, financial_year)
);

-- --------------------------------------------------------- store & market

ALTER TABLE store
    ADD COLUMN market_code     VARCHAR(10) REFERENCES market(code),
    ADD COLUMN legal_entity_id UUID REFERENCES legal_entity(id);

CREATE INDEX idx_store_market ON store(market_code);
CREATE INDEX idx_store_legal_entity ON store(legal_entity_id);

-- ----------------------------------------------------- warehouse additions

ALTER TABLE warehouse
    -- Customer-facing name; `name` stays the operational one ('BLR-DC-01').
    ADD COLUMN display_name        VARCHAR(160),
    -- GST state code, distinct from the free-text `state` display name.
    ADD COLUMN state_code          VARCHAR(2) CHECK (state_code IS NULL OR state_code ~ '^[0-9]{2}$'),
    -- The registration that invoices anything dispatched from here.
    ADD COLUMN gst_registration_id UUID REFERENCES gst_registration(id),
    -- Sourcing inputs (SAP Warehouse.priority / .score analogues). Priority also
    -- exists per store on store_warehouse; this is the global default.
    ADD COLUMN sourcing_priority   INT NOT NULL DEFAULT 0,
    ADD COLUMN reliability_score   NUMERIC(5,2) NOT NULL DEFAULT 0,
    -- Ops kill-switch: excludes a location from sourcing without deactivating it.
    -- Stocktake, festival rush, short staffing, or an automatic ban after a decline.
    ADD COLUMN sourcing_enabled    BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN sourcing_banned_until TIMESTAMPTZ;

CREATE INDEX idx_warehouse_sourcing
    ON warehouse(warehouse_type, sourcing_enabled, active)
    WHERE sourcing_enabled AND active;

-- ------------------------------------------------- retail opening hours

-- Only retail locations have these; a distribution centre has no opening hours,
-- which is why they are a separate table rather than nullable columns.
CREATE TABLE store_opening_hours (
    warehouse_id UUID NOT NULL REFERENCES warehouse(id) ON DELETE CASCADE,
    day_of_week  SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),  -- ISO: 1=Monday
    opens_at     TIME,
    closes_at    TIME,
    closed       BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (warehouse_id, day_of_week),
    CHECK (closed OR (opens_at IS NOT NULL AND closes_at IS NOT NULL))
);

-- Festivals, regional holidays and one-off closures. India has enough
-- state-specific holidays that a weekly schedule alone is not usable.
CREATE TABLE store_opening_exception (
    warehouse_id   UUID NOT NULL REFERENCES warehouse(id) ON DELETE CASCADE,
    exception_date DATE NOT NULL,
    opens_at       TIME,
    closes_at      TIME,
    closed         BOOLEAN NOT NULL DEFAULT TRUE,
    note           VARCHAR(200),
    PRIMARY KEY (warehouse_id, exception_date),
    CHECK (closed OR (opens_at IS NOT NULL AND closes_at IS NOT NULL))
);

-- ----------------------------------------------------- consignment & tax

ALTER TABLE consignment
    -- Which registration invoices THIS parcel. A two-origin order carries two
    -- invoices under two GSTINs, so this cannot live on the order.
    ADD COLUMN gst_registration_id    UUID REFERENCES gst_registration(id),
    -- Destination state, captured at dispatch: place of supply for GST.
    ADD COLUMN place_of_supply_state  VARCHAR(2)
        CHECK (place_of_supply_state IS NULL OR place_of_supply_state ~ '^[0-9]{2}$'),
    -- Derived from origin vs destination state, but stored because the
    -- registration's state can be corrected later and invoices must not move.
    ADD COLUMN tax_treatment          VARCHAR(20)
        CHECK (tax_treatment IS NULL OR tax_treatment IN ('INTRA_STATE','INTER_STATE','EXPORT')),
    ADD COLUMN invoice_number         VARCHAR(40),
    ADD COLUMN invoice_issued_at      TIMESTAMPTZ,
    -- Set when a store declines an allocated consignment; drives re-sourcing
    -- and the automatic sourcing ban.
    ADD COLUMN declined_at            TIMESTAMPTZ,
    ADD COLUMN decline_reason         VARCHAR(200);

-- Invoice numbers are unique within a registration, not globally.
CREATE UNIQUE INDEX uq_consignment_invoice
    ON consignment(gst_registration_id, invoice_number)
    WHERE invoice_number IS NOT NULL;

-- ------------------------------------------------------------- outbox

-- Written in the SAME transaction as the business change it describes. This is
-- what makes "the order was placed but the notification never sent" impossible
-- rather than merely rare, and it removes the need for a broker in Wave 2.
CREATE TABLE outbox_event (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type  VARCHAR(60) NOT NULL,                -- 'ORDER', 'PRODUCT'
    aggregate_id    UUID NOT NULL,
    event_type      VARCHAR(80) NOT NULL,                -- 'OrderPlaced'
    payload         JSONB NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- NULL = not yet dispatched. Kept rather than deleted so a consumer can be
    -- replayed and so ordering can be audited after an incident.
    processed_at    TIMESTAMPTZ,
    attempts        INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error      VARCHAR(1000)
);

-- The dispatcher's only query: due, unprocessed, oldest first. Partial index so
-- it stays small as processed rows accumulate.
CREATE INDEX idx_outbox_due
    ON outbox_event(next_attempt_at, created_at)
    WHERE processed_at IS NULL;

CREATE INDEX idx_outbox_aggregate ON outbox_event(aggregate_type, aggregate_id);
