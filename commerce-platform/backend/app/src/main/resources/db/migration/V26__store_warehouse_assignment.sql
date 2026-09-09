-- ============================================================================
-- V26 — Store Management, Phase 3: Channels, Warehouse assignment,
-- Payment/Delivery method assignment — permissions only.
--
-- No new schema for warehouse assignment: `store_warehouse` (store_id,
-- warehouse_id, priority) already exists from V1, already read by
-- WarehouseQueryRepository for order sourcing and BOPIS pickup lookups —
-- it simply had no admin write API or screen until now. Building a second,
-- differently-shaped table alongside it (as this migration originally did,
-- before the collision was caught by the test suite) would have split one
-- concept across two tables for no reason. `store_channel` and
-- `website_payment_method`/`website_delivery_method` already have their own
-- tables from V24 — this migration only adds the permissions the new
-- screens need.
-- ============================================================================

INSERT INTO permission (code, description) VALUES
    ('STORE_WAREHOUSE_MANAGE',   'Assign warehouses to a store'),
    ('STORE_CHANNEL_MANAGE',     'Manage a store''s sales channels'),
    ('WEBSITE_PAYMENT_MANAGE',   'Assign payment methods to a website'),
    ('WEBSITE_DELIVERY_MANAGE',  'Assign delivery methods to a website');

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'STORE_WAREHOUSE_MANAGE'), ('ADMIN', 'STORE_CHANNEL_MANAGE'),
    ('ADMIN', 'WEBSITE_PAYMENT_MANAGE'), ('ADMIN', 'WEBSITE_DELIVERY_MANAGE'),
    ('SUPER_ADMIN', 'STORE_WAREHOUSE_MANAGE'), ('SUPER_ADMIN', 'STORE_CHANNEL_MANAGE'),
    ('SUPER_ADMIN', 'WEBSITE_PAYMENT_MANAGE'), ('SUPER_ADMIN', 'WEBSITE_DELIVERY_MANAGE'),
    ('STORE_MANAGER', 'STORE_WAREHOUSE_MANAGE'), ('STORE_MANAGER', 'STORE_CHANNEL_MANAGE'),
    ('STORE_MANAGER', 'WEBSITE_PAYMENT_MANAGE'), ('STORE_MANAGER', 'WEBSITE_DELIVERY_MANAGE');
