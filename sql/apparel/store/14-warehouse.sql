-- Apparel: the Kolkata DC, and the store it ships for
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

INSERT INTO warehouse (code, name, warehouse_type, state, state_code, country,
                       ships_orders, sourcing_enabled, active)
VALUES ('KOL-DC', 'Kolkata Distribution Centre', 'DISTRIBUTION_CENTER',
        'West Bengal', '19', 'IN', true, true, true)
ON CONFLICT (code) DO NOTHING;

UPDATE warehouse
   SET state_code = '19',
       gst_registration_id = (SELECT id FROM gst_registration WHERE state_code = '19')
 WHERE code = 'KOL-DC';

INSERT INTO store_warehouse (store_id, warehouse_id)
SELECT s.id, w.id FROM store s, warehouse w WHERE s.code = 'IN-WEB' AND w.code = 'KOL-DC'
ON CONFLICT DO NOTHING;

COMMIT;
