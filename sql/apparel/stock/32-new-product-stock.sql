-- Apparel: stock for the second wave
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)
SELECT pv.id, w.id, 10
  FROM product_variant pv
  JOIN product p ON p.id = pv.product_id
  CROSS JOIN warehouse w
 WHERE w.code = 'KOL-DC'
   AND p.code IN ('SAREE-MATKA-045','SAREE-LINEN-052','SAREE-ZARI-063','SAREE-OMBRE-071',
                   'SAREE-CHIFFON-089','SAREE-PALLU-096','SAREE-EMBR-104','SAREE-FUCHSIA-118',
                   'SAREE-CHAMP-127','SAREE-ROYAL-135','SAREE-FLORAL-142','SAREE-MINT-148',
                   'SAREE-MAROON-156','SAREE-PURPLE-163',
                   'MEN-KURTA-058','MEN-KURTA-066','MEN-KURTA-074','MEN-KURTA-082','MEN-KURTA-099')
ON CONFLICT (variant_id, warehouse_id) DO NOTHING;

COMMIT;
