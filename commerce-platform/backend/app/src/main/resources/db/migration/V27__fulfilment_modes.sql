-- ============================================================================
-- V27 — Three sourcing/fulfilment modes: owned DC, 3PL warehouse, drop-ship
-- vendor.
--
-- Until now `warehouse_type` carried 'PARTNER_3PL' as a permitted value and
-- nothing anywhere read it: a 3PL warehouse behaved exactly like an owned
-- distribution centre, and drop-shipping had no representation at all. The
-- gap this closes is not "which building" — that is what warehouse_type has
-- always meant — but "who physically dispatches the parcel, and over what
-- interface". Those are different questions: an owned DC and a 3PL site can
-- both be a DISTRIBUTION_CENTER, and only the second needs an API call to
-- get a parcel moving.
--
-- So `fulfilment_mode` is added alongside warehouse_type rather than folded
-- into it, and the external-integration details live on their own
-- `fulfilment_partner` row rather than as more columns on warehouse — a
-- single 3PL operator or vendor routinely serves several sites, and
-- duplicating its endpoint and credentials per site is how two of them drift
-- apart.
-- ============================================================================

-- A 3PL operator or a drop-ship vendor. Owned DCs have no partner row: there
-- is no external party to call, which is precisely what makes them "owned".
CREATE TABLE fulfilment_partner (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            VARCHAR(60) NOT NULL UNIQUE,
    name            VARCHAR(160) NOT NULL,
    mode            VARCHAR(20) NOT NULL
                        CHECK (mode IN ('THIRD_PARTY_3PL', 'DROP_SHIP_VENDOR')),
    endpoint_url    VARCHAR(500) NOT NULL,
    -- A reference into the secret manager, never the secret itself — the same
    -- rule merchant_account.webhook_secret_ref already follows (V8).
    credentials_ref VARCHAR(200),
    -- What the partner promises, for expected-dispatch display. Not enforced
    -- here: an SLA breach is an operational alert, not a constraint violation.
    lead_time_days  SMALLINT NOT NULL DEFAULT 2 CHECK (lead_time_days >= 0),
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version     BIGINT NOT NULL DEFAULT 0
);

-- A drop-ship vendor is a sourcing origin but not a building anyone operates,
-- so warehouse_type gains a value for it rather than being misreported as a
-- distribution centre.
ALTER TABLE warehouse DROP CONSTRAINT warehouse_warehouse_type_check;
ALTER TABLE warehouse ADD CONSTRAINT warehouse_warehouse_type_check
    CHECK (warehouse_type IN ('DISTRIBUTION_CENTER', 'RETAIL_STORE', 'DARK_STORE',
                              'PARTNER_3PL', 'VENDOR'));

ALTER TABLE warehouse
    ADD COLUMN fulfilment_mode VARCHAR(20) NOT NULL DEFAULT 'OWNED_DC'
        CHECK (fulfilment_mode IN ('OWNED_DC', 'THIRD_PARTY_3PL', 'DROP_SHIP_VENDOR')),
    ADD COLUMN fulfilment_partner_id UUID REFERENCES fulfilment_partner(id);

-- Every site that was already flagged as third-party keeps that meaning under
-- the new column; everything else is, by definition, dispatched in-house.
UPDATE warehouse SET fulfilment_mode = 'THIRD_PARTY_3PL' WHERE warehouse_type = 'PARTNER_3PL';

-- A mode that needs an external call must name who to call; an owned DC must
-- not, since there is nobody. Enforced rather than documented: a 3PL site with
-- no partner is undispatchable, and the failure would otherwise surface as a
-- null endpoint at the moment a customer's parcel was due to move.
ALTER TABLE warehouse ADD CONSTRAINT warehouse_partner_matches_mode CHECK (
    (fulfilment_mode = 'OWNED_DC' AND fulfilment_partner_id IS NULL)
 OR (fulfilment_mode <> 'OWNED_DC' AND fulfilment_partner_id IS NOT NULL));

CREATE INDEX idx_warehouse_fulfilment_mode ON warehouse(fulfilment_mode, active);

-- ------------------------------------------------------------- consignment
-- What actually dispatched this parcel, recorded on the parcel. Derived from
-- the warehouse at dispatch time rather than read back through it forever: a
-- site can be re-contracted from one 3PL to another, and a parcel that has
-- already shipped must keep saying who really shipped it — the same reasoning
-- consignment.gst_registration_id is stamped rather than re-derived (V1).
ALTER TABLE consignment
    ADD COLUMN fulfilment_mode       VARCHAR(20),
    ADD COLUMN fulfilment_partner_id UUID REFERENCES fulfilment_partner(id),
    -- The partner's own identifier for this dispatch: a 3PL's shipment id, a
    -- vendor's order id. Null for an owned DC, which has no counterparty.
    ADD COLUMN partner_reference     VARCHAR(120),
    ADD COLUMN dispatched_at         TIMESTAMPTZ;

CREATE INDEX idx_consignment_partner_reference ON consignment(partner_reference)
    WHERE partner_reference IS NOT NULL;

-- ------------------------------------------------------------- permissions
INSERT INTO permission (code, description) VALUES
    ('FULFILMENT_DISPATCH',        'Dispatch a consignment to its fulfilment source'),
    ('FULFILMENT_PARTNER_MANAGE',  'Manage 3PL operators and drop-ship vendors');

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'FULFILMENT_DISPATCH'), ('ADMIN', 'FULFILMENT_PARTNER_MANAGE'),
    ('SUPER_ADMIN', 'FULFILMENT_DISPATCH'), ('SUPER_ADMIN', 'FULFILMENT_PARTNER_MANAGE'),
    -- INVENTORY_MANAGER already owns warehouses and stock; dispatching from one
    -- is the same operational job, not a wider one.
    ('INVENTORY_MANAGER', 'FULFILMENT_DISPATCH'), ('INVENTORY_MANAGER', 'FULFILMENT_PARTNER_MANAGE');
