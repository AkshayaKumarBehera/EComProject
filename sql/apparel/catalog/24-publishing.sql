-- Apparel: publishing every product to IN-WEB
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- Publish everything to IN-WEB.
INSERT INTO product_store (product_id, store_id, visible, published_at)
SELECT p.id, s.id, true, now() FROM product p CROSS JOIN store s WHERE s.code = 'IN-WEB'
ON CONFLICT (product_id, store_id) DO UPDATE SET visible = true;

COMMIT;
