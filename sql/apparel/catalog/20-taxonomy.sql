-- ============================================================================
-- Seed: the merchandising taxonomy.
--
-- Apparel is the department root. Beneath it, the shopper-facing navigation is
-- gender/age group -> group -> garment type, with one additional level where a
-- garment family needs it (Kurtas -> Long/Short/Sets).
--
-- "Collections" sits beside Clothing rather than beneath it, because a
-- collection cuts across garment types: the festive edit contains kurtas, sarees
-- and jewellery. This is the DAG earning its keep — those products belong to
-- both their garment category and their collection, with no duplication.
--
-- Idempotent: safe to re-run against an existing database.
-- ============================================================================

-- Its own translations depend on this, so the seed does not assume run order.
INSERT INTO locale (code, name) VALUES ('en-IN', 'English (India)') ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------- categories
-- Every row lands in the apparel catalog; the shared departments are moved to
-- their own at the end of this file, once category_parent exists to walk.
-- catalog_id is NOT NULL, so it has to be supplied here rather than backfilled.
INSERT INTO category (code, catalog_id)
SELECT c.code, cat.id FROM (VALUES
  ('apparel'),
  ('women'), ('women-clothing'), ('kurtas'), ('long-kurtas'), ('short-kurtas'), ('kurta-sets'),
  ('kurtis'), ('sarees'), ('dresses'), ('jumpsuits'), ('blouses'), ('tunics'), ('tops'),
  ('bottom-wear'), ('dupattas'),
  ('women-accessories'), ('bags'), ('jewellery'), ('scarves'), ('women-footwear'),
  ('women-collections'),

  ('men'), ('men-clothing'), ('men-kurtas'), ('shirts'), ('t-shirts'), ('trousers'), ('jeans'),
  ('jackets'), ('nehru-jackets'), ('waistcoats'),
  ('men-accessories'), ('stoles'), ('footwear'),
  ('men-collections'),

  ('kids'), ('boys'), ('girls'), ('kids-accessories'),

  ('home-lifestyle'), ('bed-linen'), ('cushions-throws'), ('table-linen'),
  ('decor'), ('wellness'),

  ('festive'), ('handloom'), ('new-in'), ('sale')
  ) AS c(code)
  CROSS JOIN catalog cat
 WHERE cat.code = 'apparel'
ON CONFLICT (code) DO NOTHING;

-- ------------------------------------------------------------- display names
INSERT INTO category_translation (category_id, locale, name)
SELECT c.id, 'en-IN', v.name
  FROM (VALUES
    ('apparel','Apparel'),
    ('women','Women'), ('women-clothing','Clothing'), ('kurtas','Kurtas'),
    ('long-kurtas','Long Kurtas'), ('short-kurtas','Short Kurtas'), ('kurta-sets','Kurta Sets'),
    ('kurtis','Kurtis'), ('sarees','Sarees'), ('dresses','Dresses'), ('jumpsuits','Jumpsuits'),
    ('blouses','Blouses'), ('tunics','Tunics'), ('tops','Tops'), ('bottom-wear','Bottomwear'),
    ('dupattas','Dupattas'),
    ('women-accessories','Accessories'), ('bags','Bags'), ('jewellery','Jewellery'),
    ('scarves','Scarves'), ('women-footwear','Footwear'), ('women-collections','Collections'),

    ('men','Men'), ('men-clothing','Clothing'), ('men-kurtas','Kurtas'),
    ('shirts','Shirts'), ('t-shirts','T-Shirts'), ('trousers','Trousers'), ('jeans','Jeans'),
    ('jackets','Jackets'), ('nehru-jackets','Nehru Jackets'), ('waistcoats','Waistcoats'),
    ('men-accessories','Accessories'), ('stoles','Stoles'), ('footwear','Footwear'),
    ('men-collections','Collections'),

    ('kids','Kids'), ('boys','Boys'), ('girls','Girls'),
    ('kids-accessories','Accessories'),

    ('home-lifestyle','Home & Lifestyle'), ('bed-linen','Bed Linen'),
    ('cushions-throws','Cushions & Throws'), ('table-linen','Table Linen'),
    ('decor','Decor'), ('wellness','Wellness'),

    ('festive','Festive Edit'), ('handloom','Handloom'),
    ('new-in','New Arrivals'), ('sale','Sale')
  ) AS v(code, name)
  JOIN category c ON c.code = v.code
ON CONFLICT (category_id, locale) DO UPDATE SET name = EXCLUDED.name;

-- ------------------------------------------------------- department order
-- Roots have no parent edge, so their order cannot come from one. Without this
-- the same alphabetical fallback that would put "Bottom Wear" above "Kurtas"
-- puts "Home & Lifestyle" ahead of "Apparel".
UPDATE category SET position = v.position
  FROM (VALUES
    ('new-in', 10), ('apparel', 20), ('home-lifestyle', 30), ('sale', 40)
  ) AS v(code, position)
 WHERE category.code = v.code;

-- ------------------------------------------------------------------- edges
-- position drives menu order; without it the menu falls back to alphabetical,
-- which puts "Bottom Wear" above "Kurtas" and reads as unconsidered.
INSERT INTO category_parent (category_id, parent_id, position)
SELECT child.id, parent.id, v.position
  FROM (VALUES
    -- Apparel
    ('women','apparel',10), ('men','apparel',20), ('kids','apparel',30),

    -- Women
    ('women-clothing','women',10), ('women-accessories','women',20),
    ('jewellery','women',30), ('women-footwear','women',40), ('women-collections','women',50),
    ('kurtas','women-clothing',10), ('kurtis','women-clothing',20),
    ('sarees','women-clothing',30), ('dresses','women-clothing',40), ('jumpsuits','women-clothing',50),
    ('blouses','women-clothing',60), ('tunics','women-clothing',70), ('tops','women-clothing',80),
    ('bottom-wear','women-clothing',90), ('dupattas','women-clothing',100),
    ('long-kurtas','kurtas',10), ('short-kurtas','kurtas',20), ('kurta-sets','kurtas',30),
    ('bags','women-accessories',10), ('scarves','women-accessories',20),

    -- Men
    ('men-clothing','men',10), ('men-accessories','men',20), ('men-collections','men',30),
    ('footwear','men',40),
    ('men-kurtas','men-clothing',10), ('shirts','men-clothing',20), ('t-shirts','men-clothing',30),
    ('trousers','men-clothing',40), ('jeans','men-clothing',50), ('jackets','men-clothing',60),
    ('waistcoats','men-clothing',70), ('nehru-jackets','jackets',10),
    ('stoles','men-accessories',10),

    -- Kids
    ('boys','kids',10), ('girls','kids',20), ('kids-accessories','kids',30),

    -- Home & Lifestyle
    ('bed-linen','home-lifestyle',10), ('cushions-throws','home-lifestyle',20),
    ('table-linen','home-lifestyle',30), ('decor','home-lifestyle',40),
    ('wellness','home-lifestyle',50),

    -- Collections are cross-cutting: they hang under each department's
    -- Collections node as well as standing alone in the top nav.
    ('festive','women-collections',10), ('handloom','women-collections',20),
    ('festive','men-collections',10),   ('handloom','men-collections',20)
  ) AS v(child_code, parent_code, position)
  JOIN category child  ON child.code  = v.child_code
  JOIN category parent ON parent.code = v.parent_code
ON CONFLICT (category_id, parent_id) DO UPDATE SET position = EXCLUDED.position;

-- Re-parent existing categories when this seed upgrades a database that used
-- the earlier navigation. The DAG can technically retain both edges, but the
-- requested menu has Jewellery and Men's Footwear at their department level.
DELETE FROM category_parent cp
 USING category child, category parent
 WHERE cp.category_id = child.id AND cp.parent_id = parent.id
   AND ((child.code = 'jewellery' AND parent.code = 'women-accessories')
     OR (child.code = 'footwear' AND parent.code = 'men-accessories'));

-- Top level is whatever has no parent row: Apparel, Home & Lifestyle, New
-- Arrivals and Sale. 'festive' and 'handloom' deliberately are NOT top-level
-- — they hang under each department's Collections node, and appear twice in the
-- tree because they genuinely belong to both. That duplication is the DAG doing
-- its job, not a seeding mistake.

-- ------------------------------------------------------------ catalog
-- Which catalog each category belongs to, by the same rule V65 applied when the
-- catalog entity was introduced: the departments both storefronts share go to
-- `shared`, everything else here is apparel.
--
-- Assigned by subtree rather than per row, because the taxonomy is a DAG and a
-- category is reached by more than one path — 'festive' and 'handloom' sit under
-- both Men and Women. Runs last, after category_parent exists, since there is no
-- subtree to walk before then.
WITH RECURSIVE shared(id) AS (
    SELECT id FROM category WHERE code IN ('home-lifestyle', 'sale')
    UNION
    SELECT child.id
      FROM shared s
      JOIN category_parent cp ON cp.parent_id = s.id
      JOIN category child     ON child.id = cp.category_id
)
UPDATE category c
   SET catalog_id = (SELECT id FROM catalog WHERE code = 'shared')
  FROM shared s
 WHERE c.id = s.id AND c.catalog_id IS DISTINCT FROM (SELECT id FROM catalog WHERE code = 'shared');

-- Anything this file created and did not hand to `shared`. Scoped to unassigned
-- rows so it cannot reach across and claim another store's categories.
UPDATE category
   SET catalog_id = (SELECT id FROM catalog WHERE code = 'apparel')
 WHERE catalog_id IS NULL;
