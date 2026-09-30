-- Electronics: publishing into the store and website
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ----------------------------------------------------------- 8. publishing
-- Two gates, both required. product_store makes it sellable in the store at
-- all; product_website decides which of that store's sites shows it.
INSERT INTO product_store (product_id, store_id, visible)
SELECT p.id, s.id, true
  FROM product p, store s
 WHERE p.code LIKE 'ELEC-%' AND s.code = 'IN-ELEC'
   AND NOT EXISTS (SELECT 1 FROM product_store ps
                    WHERE ps.product_id = p.id AND ps.store_id = s.id);

INSERT INTO product_website (product_id, website_id, visible)
SELECT p.id, w.id, true
  FROM product p, website w
 WHERE p.code LIKE 'ELEC-%' AND w.code = 'ELEC-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM product_website pw
                    WHERE pw.product_id = p.id AND pw.website_id = w.id);


COMMIT;
