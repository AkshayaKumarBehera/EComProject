-- Electronics: brand and categories
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- -------------------------------------------------- 4. brand and categories
INSERT INTO brand (code, name, active)
SELECT 'voltara', 'Voltara', true
 WHERE NOT EXISTS (SELECT 1 FROM brand WHERE code = 'voltara');

-- catalog_id is NOT NULL, so it is set here rather than backfilled: these
-- categories are the electronics catalog, and nothing else should claim them.
INSERT INTO category (code, status, catalog_id)
SELECT c.code, 'ACTIVE', cat.id
  FROM (VALUES ('electronics'), ('audio'), ('power-accessories')) AS c(code)
  CROSS JOIN catalog cat
 WHERE cat.code = 'electronics'
   AND NOT EXISTS (SELECT 1 FROM category e WHERE e.code = c.code);

INSERT INTO category_translation (category_id, locale, name)
SELECT c.id, 'en-IN', t.name
  FROM category c
  JOIN (VALUES ('electronics', 'Electronics'),
               ('audio', 'Audio'),
               ('power-accessories', 'Power and accessories')) AS t(code, name) ON t.code = c.code
 WHERE NOT EXISTS (SELECT 1 FROM category_translation ct
                    WHERE ct.category_id = c.id AND ct.locale = 'en-IN');

-- audio and power-accessories hang under electronics, so the listing for the
-- parent shows everything beneath it — which is what a shopper means by it.
INSERT INTO category_parent (category_id, parent_id)
SELECT child.id, parent.id
  FROM category child, category parent
 WHERE parent.code = 'electronics' AND child.code IN ('audio', 'power-accessories')
   AND NOT EXISTS (SELECT 1 FROM category_parent cp
                    WHERE cp.category_id = child.id AND cp.parent_id = parent.id);


COMMIT;
