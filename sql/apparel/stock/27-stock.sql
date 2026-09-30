-- Apparel: stock in the Kolkata DC
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- Stock every variant, with two deliberately awkward cases so the product page
-- has something real to show: one colour sold out, one nearly gone.
INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)
SELECT pv.id, w.id, 8 FROM product_variant pv, warehouse w WHERE w.code = 'KOL-DC'
ON CONFLICT (variant_id, warehouse_id) DO NOTHING;

UPDATE stock_level SET quantity_on_hand = 0
 WHERE variant_id = (SELECT id FROM product_variant WHERE sku = 'KURTA-CHIK-001-MAROON');
UPDATE stock_level SET quantity_on_hand = 2
 WHERE variant_id = (SELECT id FROM product_variant WHERE sku = 'KURTA-CHIK-001-OFF-WHITE');

COMMIT;
