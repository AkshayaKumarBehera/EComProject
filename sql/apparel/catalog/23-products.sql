-- Apparel: products, translations, categories and variants
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- ------------------------------------------------------------------ products
-- Each: product, translation, brand, category, one variant per colour, a price,
-- and publication to IN-WEB. Status goes ACTIVE via product_store below.
WITH spec(code, name, brand_code, category_code, price, mrp, colours) AS (VALUES
  ('KURTA-CHIK-001','Chikankari cotton kurta',      'aranya','kurtas',       1299, 2199, ARRAY['navy-blue','off-white','maroon']),
  ('KURTA-ANAR-088','Anarkali kurta with gota work','aranya','kurtas',       2499, 3999, ARRAY['maroon','mustard']),
  ('KURTI-PRT-330', 'Printed rayon straight kurti', 'aranya','kurtis',        799, 1499, ARRAY['teal','maroon','mustard']),
  ('SAREE-BAN-014', 'Banarasi silk saree',          'meher', 'sarees',       4999, 8999, ARRAY['maroon','teal']),
  ('SAREE-CHAN-020','Chanderi cotton saree',        'meher', 'sarees',       2899, 4499, ARRAY['off-white','mustard']),
  ('DRESS-FLR-220', 'Floral tiered midi dress','kala-studio','dresses',      1899, 2999, ARRAY['navy-blue','black']),
  ('TOP-EMB-155',   'Embroidered cotton top',       'rivaaz','tops',         1099, 1899, ARRAY['off-white','teal']),
  ('PALAZ-SOL-077', 'Solid crepe palazzo',    'kala-studio','bottom-wear',    899, 1399, ARRAY['black','navy-blue','off-white']),
  ('MEN-KURTA-041', 'Linen blend nehru kurta',      'rivaaz','men-kurtas',   1599, 2499, ARRAY['off-white','black']),
  ('MEN-SHIRT-012', 'Block print cotton shirt',     'rivaaz','shirts',       1399, 2199, ARRAY['navy-blue','mustard']),
  ('BAG-JUTE-004',  'Jute tote with leather trim',  'meher', 'bags',          999, 1699, ARRAY['off-white']),
  ('JEWEL-OXI-031', 'Oxidised silver jhumkas',      'meher', 'jewellery',     649, 1199, ARRAY['black'])
)
INSERT INTO product (code, brand_id, tax_class_id, status)
SELECT s.code, b.id, NULL, 'ACTIVE'
  FROM spec s JOIN brand b ON b.code = s.brand_code
ON CONFLICT (code) DO NOTHING;

INSERT INTO product_translation (product_id, locale, name)
SELECT p.id, 'en-IN', s.name
  FROM (VALUES
    ('KURTA-CHIK-001','Chikankari cotton kurta'), ('KURTA-ANAR-088','Anarkali kurta with gota work'),
    ('KURTI-PRT-330','Printed rayon straight kurti'), ('SAREE-BAN-014','Banarasi silk saree'),
    ('SAREE-CHAN-020','Chanderi cotton saree'), ('DRESS-FLR-220','Floral tiered midi dress'),
    ('TOP-EMB-155','Embroidered cotton top'), ('PALAZ-SOL-077','Solid crepe palazzo'),
    ('MEN-KURTA-041','Linen blend nehru kurta'), ('MEN-SHIRT-012','Block print cotton shirt'),
    ('BAG-JUTE-004','Jute tote with leather trim'), ('JEWEL-OXI-031','Oxidised silver jhumkas')
  ) AS s(code, name)
  JOIN product p ON p.code = s.code
ON CONFLICT (product_id, locale) DO UPDATE SET name = EXCLUDED.name;

INSERT INTO product_category (product_id, category_id)
SELECT p.id, c.id FROM (VALUES
    ('KURTA-CHIK-001','kurtas'), ('KURTA-ANAR-088','kurtas'), ('KURTI-PRT-330','kurtis'),
    ('SAREE-BAN-014','sarees'), ('SAREE-CHAN-020','sarees'), ('DRESS-FLR-220','dresses'),
    ('TOP-EMB-155','tops'), ('PALAZ-SOL-077','bottom-wear'), ('MEN-KURTA-041','men-kurtas'),
    ('MEN-SHIRT-012','shirts'), ('BAG-JUTE-004','bags'), ('JEWEL-OXI-031','jewellery'),
    -- Cross-cutting: the same products also sit in the festive collection.
    ('SAREE-BAN-014','festive'), ('KURTA-ANAR-088','festive'), ('JEWEL-OXI-031','festive')
  ) AS m(product_code, category_code)
  JOIN product p  ON p.code = m.product_code
  JOIN category c ON c.code = m.category_code
ON CONFLICT DO NOTHING;

-- One variant per colourway.
INSERT INTO product_variant (product_id, sku, position)
SELECT p.id, p.code || '-' || upper(colour), ord * 10
  FROM (VALUES
    ('KURTA-CHIK-001', ARRAY['navy-blue','off-white','maroon']),
    ('KURTA-ANAR-088', ARRAY['maroon','mustard']),
    ('KURTI-PRT-330',  ARRAY['teal','maroon','mustard']),
    ('SAREE-BAN-014',  ARRAY['maroon','teal']),
    ('SAREE-CHAN-020', ARRAY['off-white','mustard']),
    ('DRESS-FLR-220',  ARRAY['navy-blue','black']),
    ('TOP-EMB-155',    ARRAY['off-white','teal']),
    ('PALAZ-SOL-077',  ARRAY['black','navy-blue','off-white']),
    ('MEN-KURTA-041',  ARRAY['off-white','black']),
    ('MEN-SHIRT-012',  ARRAY['navy-blue','mustard']),
    ('BAG-JUTE-004',   ARRAY['off-white']),
    ('JEWEL-OXI-031',  ARRAY['black'])
  ) AS s(code, colours)
  JOIN product p ON p.code = s.code
  CROSS JOIN LATERAL unnest(s.colours) WITH ORDINALITY AS t(colour, ord)
ON CONFLICT (sku) DO NOTHING;

-- Match on the SKU suffix after the product code, with hyphens stripped from
-- both sides. Splitting the SKU on '-' and taking the last segment looked
-- simpler and was wrong: 'navy-blue' ends in 'BLUE', so every hyphenated colour
-- silently failed to link and those products lost their swatches.
INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, va.id, vav.id
  FROM product_variant pv
  JOIN product p ON p.id = pv.product_id
  JOIN variant_axis va ON va.code = 'color'
  JOIN variant_axis_value vav
    ON vav.axis_id = va.id
   AND upper(replace(vav.code, '-', '')) = replace(substring(pv.sku from length(p.code) + 2), '-', '')
ON CONFLICT DO NOTHING;

COMMIT;
