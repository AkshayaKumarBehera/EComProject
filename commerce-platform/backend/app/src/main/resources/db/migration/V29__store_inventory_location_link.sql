-- V29 — Make the relationship between a customer-facing physical store and its
-- stock-holding inventory location explicit.
--
-- `warehouse` is the established polymorphic inventory-location table: its
-- warehouse_type already includes RETAIL_STORE, DISTRIBUTION_CENTER,
-- DARK_STORE, and PARTNER_3PL. Stock, reservations and movements deliberately
-- continue to point at it, so this migration does not create a competing stock
-- table or duplicate inventory rows.

CREATE TABLE store_location_inventory_location (
    store_location_id UUID PRIMARY KEY REFERENCES store_location(id) ON DELETE CASCADE,
    warehouse_id      UUID NOT NULL UNIQUE REFERENCES warehouse(id) ON DELETE RESTRICT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE store_location_inventory_location IS
    'Optional one-to-one link from a customer-facing physical store location to its RETAIL_STORE inventory location.';
