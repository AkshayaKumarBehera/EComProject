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
-- express never is. Store-wide (no country), because India is the store's home
-- and every INR cart is an Indian one.
INSERT INTO delivery_cost (delivery_mode_id, store_id, currency, min_order_value, cost)
SELECT dm.id, s.id, 'INR', v.min_value, v.cost
  FROM (VALUES ('standard', 0, 99), ('standard', 999, 0), ('express', 0, 199))
         AS v(mode, min_value, cost)
  JOIN delivery_mode dm ON dm.code = v.mode
  CROSS JOIN store s
 WHERE s.code = 'IN-WEB'
ON CONFLICT (delivery_mode_id, store_id, currency, country, min_order_value) DO NOTHING;

-- International: one ladder per destination country, in that country's
-- currency. Country rows rather than store-wide ones per currency, so France
-- and Germany can be priced apart although both pay in euros, and a euro
-- country nobody has priced yet gets no delivery rather than another
-- country's. These are starting figures — operators change them in the
-- Backoffice under Base Store → Delivery Methods.
--
-- The countries are the ones this store's website markets serve today. A
-- price for a country with no market is never quoted — no cart can be in it —
-- so the list is explicit rather than derived from the markets, which are
-- created in the Backoffice and do not exist yet on a fresh load.
INSERT INTO delivery_cost (delivery_mode_id, store_id, currency, country, min_order_value, cost)
SELECT dm.id, s.id, v.currency, v.country, v.min_value, v.cost
  FROM (VALUES
        ('US', 'USD', 'standard', 0, 14.99), ('US', 'USD', 'standard', 150, 0), ('US', 'USD', 'express', 0, 29.99),
        ('GB', 'GBP', 'standard', 0, 11.99), ('GB', 'GBP', 'standard', 120, 0), ('GB', 'GBP', 'express', 0, 24.99),
        ('DE', 'EUR', 'standard', 0, 12.99), ('DE', 'EUR', 'standard', 130, 0), ('DE', 'EUR', 'express', 0, 26.99),
        ('FR', 'EUR', 'standard', 0, 12.99), ('FR', 'EUR', 'standard', 130, 0), ('FR', 'EUR', 'express', 0, 26.99),
        ('AU', 'AUD', 'standard', 0, 19.99), ('AU', 'AUD', 'standard', 200, 0), ('AU', 'AUD', 'express', 0, 39.99),
        ('CA', 'CAD', 'standard', 0, 18.99), ('CA', 'CAD', 'standard', 200, 0), ('CA', 'CAD', 'express', 0, 36.99),
        ('AE', 'AED', 'standard', 0, 49.00), ('AE', 'AED', 'standard', 500, 0), ('AE', 'AED', 'express', 0, 99.00),
        ('SG', 'SGD', 'standard', 0, 14.99), ('SG', 'SGD', 'standard', 150, 0), ('SG', 'SGD', 'express', 0, 29.99)
       ) AS v(country, currency, mode, min_value, cost)
  JOIN delivery_mode dm ON dm.code = v.mode
  CROSS JOIN store s
 WHERE s.code = 'IN-WEB'
ON CONFLICT (delivery_mode_id, store_id, currency, country, min_order_value) DO NOTHING;

COMMIT;
