-- ============================================================================
-- Local development seed.
--
-- The minimum to make the storefront show something: reference data, one store,
-- the taxonomy, and a handful of published, priced products.
--
-- Run AFTER category-taxonomy-seed.sql. Idempotent.
-- ============================================================================

INSERT INTO locale (code, name) VALUES ('en-IN', 'English (India)') ON CONFLICT DO NOTHING;
INSERT INTO currency (code) VALUES ('INR') ON CONFLICT DO NOTHING;

INSERT INTO store (code, name, default_locale, default_currency)
VALUES ('IN-WEB', 'Kalā India', 'en-IN', 'INR')
ON CONFLICT (code) DO NOTHING;

INSERT INTO store_locale (store_id, locale)
SELECT id, 'en-IN' FROM store WHERE code = 'IN-WEB' ON CONFLICT DO NOTHING;
INSERT INTO store_currency (store_id, currency)
SELECT id, 'INR' FROM store WHERE code = 'IN-WEB' ON CONFLICT DO NOTHING;

INSERT INTO brand (code, name) VALUES
  ('aranya','Aranya'), ('meher','Meher'), ('rivaaz','Rivaaz'), ('kala-studio','Kalā Studio')
ON CONFLICT (code) DO NOTHING;

-- Colour axis, so listing tiles can show swatches.
INSERT INTO variant_axis (code, position) VALUES ('color', 10) ON CONFLICT (code) DO NOTHING;
INSERT INTO variant_axis_value (axis_id, code, position)
SELECT a.id, v.code, v.pos FROM variant_axis a,
  (VALUES ('navy-blue',10),('off-white',20),('maroon',30),('mustard',40),
          ('teal',50),('black',60)) AS v(code,pos)
 WHERE a.code = 'color'
ON CONFLICT (axis_id, code) DO NOTHING;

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

-- Style-level price, so every variant resolves.
INSERT INTO price_row (product_id, currency, amount, mrp)
SELECT p.id, 'INR', s.price, s.mrp
  FROM (VALUES
    ('KURTA-CHIK-001',1299,2199), ('KURTA-ANAR-088',2499,3999), ('KURTI-PRT-330',799,1499),
    ('SAREE-BAN-014',4999,8999), ('SAREE-CHAN-020',2899,4499), ('DRESS-FLR-220',1899,2999),
    ('TOP-EMB-155',1099,1899), ('PALAZ-SOL-077',899,1399), ('MEN-KURTA-041',1599,2499),
    ('MEN-SHIRT-012',1399,2199), ('BAG-JUTE-004',999,1699), ('JEWEL-OXI-031',649,1199)
  ) AS s(code, price, mrp)
  JOIN product p ON p.code = s.code
 WHERE NOT EXISTS (SELECT 1 FROM price_row pr WHERE pr.product_id = p.id);

-- A size surcharge on one style, so a "from ₹X" tile appears in the grid.
INSERT INTO price_row (variant_id, currency, amount, mrp)
SELECT pv.id, 'INR', 1499, 2199
  FROM product_variant pv JOIN product p ON p.id = pv.product_id
 WHERE p.code = 'KURTA-CHIK-001' AND pv.sku LIKE '%MAROON'
   AND NOT EXISTS (SELECT 1 FROM price_row pr WHERE pr.variant_id = pv.id);

-- Publish everything to IN-WEB.
INSERT INTO product_store (product_id, store_id, visible, published_at)
SELECT p.id, s.id, true, now() FROM product p CROSS JOIN store s WHERE s.code = 'IN-WEB'
ON CONFLICT (product_id, store_id) DO UPDATE SET visible = true;

-- ---------------------------------------------------------------- GST
-- India taxes apparel at 5% up to ₹1,000 per item and 12% above it. The
-- threshold is exclusive: an item at exactly ₹1,000 takes the LOWER rate.
INSERT INTO tax_class (code, name, hsn_code)
VALUES ('gst-apparel', 'Apparel (GST)', '6109') ON CONFLICT (code) DO NOTHING;

INSERT INTO tax_rate (tax_class_id, country, rate, min_item_value, valid_from)
SELECT tc.id, 'IN', v.rate, v.threshold, now() - interval '1 year'
  FROM tax_class tc, (VALUES (0.0500, 0), (0.1200, 1000)) AS v(rate, threshold)
 WHERE tc.code = 'gst-apparel'
   AND NOT EXISTS (SELECT 1 FROM tax_rate r WHERE r.tax_class_id = tc.id
                                              AND r.min_item_value = v.threshold);

UPDATE product SET tax_class_id = (SELECT id FROM tax_class WHERE code = 'gst-apparel')
 WHERE tax_class_id IS NULL;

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
ON CONFLICT (delivery_mode_id, store_id, currency, min_order_value) DO NOTHING;

-- ---------------------------------------------------------------- COD
-- Capped because return-to-origin losses on a high-value COD parcel exceed the
-- margin on it.
UPDATE store SET cod_enabled = true, cod_surcharge = 49, cod_max_order_value = 5000
 WHERE code = 'IN-WEB';

-- ------------------------------------------------- selling entity & fulfilment
-- An order cannot be placed without these: the dispatching warehouse determines
-- which GST registration invoices the sale, and the store determines which
-- merchant account receives the money. Both are enforced at placement rather
-- than discovered at reconciliation.
INSERT INTO legal_entity (code, legal_name, pan, registered_address)
VALUES ('KALA-IN', 'Kalā Retail Private Limited', 'AAACI1195H', 'Kolkata, West Bengal')
ON CONFLICT (code) DO NOTHING;

-- GST registration is per STATE. A second dispatch state means a second row here.
INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin, invoice_series_prefix)
SELECT id, '19', 'West Bengal', '19AAACI1195H1ZS', 'WB' FROM legal_entity WHERE code = 'KALA-IN'
ON CONFLICT (legal_entity_id, state_code) DO NOTHING;

-- 'stub' matches StubPaymentGateway; switch to 'razorpay' when those credentials
-- are configured. The merchant id is what a refund would be issued through.
INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
SELECT id, 'stub', 'acct_kala_in' FROM legal_entity WHERE code = 'KALA-IN'
ON CONFLICT (gateway, merchant_id) DO NOTHING;

INSERT INTO store_merchant_account (store_id, merchant_account_id, priority)
SELECT s.id, ma.id, 0
  FROM store s, merchant_account ma
 WHERE s.code = 'IN-WEB' AND ma.merchant_id = 'acct_kala_in'
ON CONFLICT (store_id, merchant_account_id) DO NOTHING;

INSERT INTO warehouse (code, name, warehouse_type, state, state_code, country,
                       ships_orders, sourcing_enabled, active)
VALUES ('KOL-DC', 'Kolkata Distribution Centre', 'DISTRIBUTION_CENTER',
        'West Bengal', '19', 'IN', true, true, true)
ON CONFLICT (code) DO NOTHING;

UPDATE warehouse
   SET state_code = '19',
       gst_registration_id = (SELECT id FROM gst_registration WHERE state_code = '19')
 WHERE code = 'KOL-DC';

INSERT INTO store_warehouse (store_id, warehouse_id)
SELECT s.id, w.id FROM store s, warehouse w WHERE s.code = 'IN-WEB' AND w.code = 'KOL-DC'
ON CONFLICT DO NOTHING;

-- Stock every variant, with two deliberately awkward cases so the product page
-- has something real to show: one colour sold out, one nearly gone.
INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)
SELECT pv.id, w.id, 8 FROM product_variant pv, warehouse w WHERE w.code = 'KOL-DC'
ON CONFLICT (variant_id, warehouse_id) DO NOTHING;

UPDATE stock_level SET quantity_on_hand = 0
 WHERE variant_id = (SELECT id FROM product_variant WHERE sku = 'KURTA-CHIK-001-MAROON');
UPDATE stock_level SET quantity_on_hand = 2
 WHERE variant_id = (SELECT id FROM product_variant WHERE sku = 'KURTA-CHIK-001-OFF-WHITE');
