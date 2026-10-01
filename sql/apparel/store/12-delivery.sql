-- Apparel: delivery modes and their cost rungs
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- ----------------------------------------------------------- delivery
INSERT INTO delivery_mode (code) VALUES ('standard'), ('express')
ON CONFLICT (code) DO NOTHING;

-- A rung says "from this order value upward, delivery costs this much", so free
-- shipping is simply a rung priced at zero. Standard is free from ₹999;
-- express never is.
INSERT INTO delivery_cost (delivery_mode_id, store_id, currency, min_order_value, cost)
SELECT dm.id, s.id, 'INR', v.min_value, v.cost
  FROM (VALUES ('standard', 0, 99), ('standard', 999, 0), ('express', 0, 199))
         AS v(mode, min_value, cost)
  JOIN delivery_mode dm ON dm.code = v.mode
  CROSS JOIN store s
 WHERE s.code = 'IN-WEB'
ON CONFLICT (delivery_mode_id, store_id, currency, country, min_order_value) DO NOTHING;

COMMIT;
