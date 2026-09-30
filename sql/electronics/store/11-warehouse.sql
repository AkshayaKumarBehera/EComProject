-- Electronics: its own warehouse
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ------------------------------------------------------------ 2. warehouse
-- Its own, because electronics and apparel are not picked from the same shelf.
INSERT INTO warehouse (code, name, warehouse_type, state_code, country,
                       ships_orders, sourcing_enabled, active)
SELECT 'BLR-ELEC-DC', 'Bengaluru electronics DC', 'DISTRIBUTION_CENTER', '29', 'IN',
       true, true, true
 WHERE NOT EXISTS (SELECT 1 FROM warehouse WHERE code = 'BLR-ELEC-DC');

INSERT INTO store_warehouse (store_id, warehouse_id, priority)
SELECT s.id, w.id, 100
  FROM store s, warehouse w
 WHERE s.code = 'IN-ELEC' AND w.code = 'BLR-ELEC-DC'
   AND NOT EXISTS (SELECT 1 FROM store_warehouse sw
                    WHERE sw.store_id = s.id AND sw.warehouse_id = w.id);


COMMIT;
