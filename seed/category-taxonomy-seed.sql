-- ============================================================================
-- Seed: the merchandising taxonomy.
--
-- Three levels: department -> group -> garment type. Depth is deliberate — an
-- Indian ethnic-wear catalogue does not fit two levels ("Women > Kurtas" leaves
-- nowhere for accessories), and four makes the mega menu unnavigable on a phone.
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
INSERT INTO category (code) VALUES
  ('women'), ('women-clothing'), ('kurtas'), ('kurtis'), ('sarees'), ('dresses'),
  ('tops'), ('bottom-wear'),
  ('women-accessories'), ('bags'), ('jewellery'), ('scarves'),
  ('women-collections'),

  ('men'), ('men-clothing'), ('men-kurtas'), ('shirts'), ('trousers'), ('nehru-jackets'),
  ('men-accessories'), ('stoles'), ('footwear'),
  ('men-collections'),

  ('kids'), ('boys'), ('girls'), ('kids-accessories'),

  ('home-lifestyle'), ('bed-linen'), ('cushions-throws'), ('table-linen'),
  ('decor'), ('wellness'),

  ('festive'), ('handloom'), ('new-in'), ('sale')
ON CONFLICT (code) DO NOTHING;

-- ------------------------------------------------------------- display names
INSERT INTO category_translation (category_id, locale, name)
SELECT c.id, 'en-IN', v.name
  FROM (VALUES
    ('women','Women'), ('women-clothing','Clothing'), ('kurtas','Kurtas'),
    ('kurtis','Kurtis'), ('sarees','Sarees'), ('dresses','Dresses'),
    ('tops','Tops'), ('bottom-wear','Bottom Wear'),
    ('women-accessories','Accessories'), ('bags','Bags'), ('jewellery','Jewellery'),
    ('scarves','Scarves & Dupattas'), ('women-collections','Collections'),

    ('men','Men'), ('men-clothing','Clothing'), ('men-kurtas','Kurtas'),
    ('shirts','Shirts'), ('trousers','Trousers'), ('nehru-jackets','Nehru Jackets'),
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
-- puts "Home & Lifestyle" ahead of "Women".
UPDATE category SET position = v.position
  FROM (VALUES
    ('new-in', 10), ('women', 20), ('men', 30),
    ('kids', 40), ('home-lifestyle', 50), ('sale', 60)
  ) AS v(code, position)
 WHERE category.code = v.code;

-- ------------------------------------------------------------------- edges
-- position drives menu order; without it the menu falls back to alphabetical,
-- which puts "Bottom Wear" above "Kurtas" and reads as unconsidered.
INSERT INTO category_parent (category_id, parent_id, position)
SELECT child.id, parent.id, v.position
  FROM (VALUES
    -- Women
    ('women-clothing','women',10), ('women-accessories','women',20),
    ('women-collections','women',30),
    ('kurtas','women-clothing',10), ('kurtis','women-clothing',20),
    ('sarees','women-clothing',30), ('dresses','women-clothing',40),
    ('tops','women-clothing',50), ('bottom-wear','women-clothing',60),
    ('bags','women-accessories',10), ('jewellery','women-accessories',20),
    ('scarves','women-accessories',30),

    -- Men
    ('men-clothing','men',10), ('men-accessories','men',20), ('men-collections','men',30),
    ('men-kurtas','men-clothing',10), ('shirts','men-clothing',20),
    ('trousers','men-clothing',30), ('nehru-jackets','men-clothing',40),
    ('stoles','men-accessories',10), ('footwear','men-accessories',20),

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

-- Top level is whatever has no parent row: Women, Men, Kids, Home & Lifestyle,
-- New Arrivals and Sale. 'festive' and 'handloom' deliberately are NOT top-level
-- — they hang under each department's Collections node, and appear twice in the
-- tree because they genuinely belong to both. That duplication is the DAG doing
-- its job, not a seeding mistake.
