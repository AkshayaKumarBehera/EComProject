-- ============================================================================
-- 19 new products, sourced from the SHOOT NIK / CHARAKHA / PHOTO22 photography
-- drops that had no matching SKU in local-dev-seed.sql. See the DAM triage and
-- product-proposal review artifacts for the photo evidence behind each entry.
--
-- Run AFTER local-dev-seed.sql, product-copy-and-attributes-seed.sql and
-- product-media-seed.sql. Idempotent, same pattern as local-dev-seed.sql.
-- ============================================================================

-- New colour values. 'maroon' and 'navy-blue' already exist from local-dev-seed.
INSERT INTO variant_axis_value (axis_id, code, position)
SELECT a.id, v.code, v.pos FROM variant_axis a,
  (VALUES ('gold',70),('pink',80),('red',90),('purple',100),('green',110),
          ('emerald',120),('magenta',130),('champagne',140),('royal-blue',150),
          ('orange',160),('mint',170),('coral',180),('ivory',190),('rust',200),
          ('sky-blue',210)) AS v(code,pos)
 WHERE a.code = 'color'
ON CONFLICT (axis_id, code) DO NOTHING;

WITH spec(code, name, brand_code, category_code, price, mrp, colour) AS (VALUES
  ('SAREE-MATKA-045',  'Matka silk saree',                     'meher','sarees',    3499, 5999, 'gold'),
  ('SAREE-LINEN-052',  'Linen block-print saree',              'meher','sarees',    2199, 3499, 'pink'),
  ('SAREE-ZARI-063',   'Red silk saree with zari border',      'meher','sarees',    2999, 4999, 'red'),
  ('SAREE-OMBRE-071',  'Ombre silk saree',                     'meher','sarees',    3299, 5499, 'purple'),
  ('SAREE-CHIFFON-089','Green ombre chiffon saree',            'meher','sarees',    2799, 4499, 'green'),
  ('SAREE-PALLU-096',  'Red saree with green pallu',           'meher','sarees',    2899, 4699, 'red'),
  ('SAREE-EMBR-104',   'Emerald embroidered saree',            'meher','sarees',    3199, 5299, 'emerald'),
  ('SAREE-FUCHSIA-118','Magenta silk saree with white pallu',  'meher','sarees',    2999, 4999, 'magenta'),
  ('SAREE-CHAMP-127',  'Champagne silk saree',                 'meher','sarees',    3799, 6499, 'champagne'),
  ('SAREE-ROYAL-135',  'Royal blue saree with red trim',       'meher','sarees',    3499, 5999, 'royal-blue'),
  ('SAREE-FLORAL-142', 'Orange saree with purple floral border','meher','sarees',   2699, 4399, 'orange'),
  ('SAREE-MINT-148',   'Mint saree with printed pallu',        'meher','sarees',    2699, 4399, 'mint'),
  ('SAREE-MAROON-156', 'Maroon silk saree with gold border',   'meher','sarees',    2999, 4999, 'maroon'),
  ('SAREE-PURPLE-163', 'Purple saree with blue striped pallu', 'meher','sarees',    3199, 5299, 'purple'),
  ('MEN-KURTA-058',    'Coral cotton kurta',                   'rivaaz','men-kurtas',1499, 2399, 'coral'),
  ('MEN-KURTA-066',    'Navy blue kurta',                      'rivaaz','men-kurtas',1599, 2599, 'navy-blue'),
  ('MEN-KURTA-074',    'Ivory cotton kurta',                   'rivaaz','men-kurtas',1399, 2199, 'ivory'),
  ('MEN-KURTA-082',    'Rust brown kurta',                     'rivaaz','men-kurtas',1499, 2399, 'rust'),
  ('MEN-KURTA-099',    'Sky blue kurta',                       'rivaaz','men-kurtas',1399, 2199, 'sky-blue')
)
INSERT INTO product (code, brand_id, tax_class_id, status)
SELECT s.code, b.id, (SELECT id FROM tax_class WHERE code = 'gst-apparel'), 'ACTIVE'
  FROM spec s JOIN brand b ON b.code = s.brand_code
ON CONFLICT (code) DO NOTHING;

INSERT INTO product_translation (product_id, locale, name)
SELECT p.id, 'en-IN', s.name
  FROM (VALUES
    ('SAREE-MATKA-045',  'Matka silk saree'),
    ('SAREE-LINEN-052',  'Linen block-print saree'),
    ('SAREE-ZARI-063',   'Red silk saree with zari border'),
    ('SAREE-OMBRE-071',  'Ombre silk saree'),
    ('SAREE-CHIFFON-089','Green ombre chiffon saree'),
    ('SAREE-PALLU-096',  'Red saree with green pallu'),
    ('SAREE-EMBR-104',   'Emerald embroidered saree'),
    ('SAREE-FUCHSIA-118','Magenta silk saree with white pallu'),
    ('SAREE-CHAMP-127',  'Champagne silk saree'),
    ('SAREE-ROYAL-135',  'Royal blue saree with red trim'),
    ('SAREE-FLORAL-142', 'Orange saree with purple floral border'),
    ('SAREE-MINT-148',   'Mint saree with printed pallu'),
    ('SAREE-MAROON-156', 'Maroon silk saree with gold border'),
    ('SAREE-PURPLE-163', 'Purple saree with blue striped pallu'),
    ('MEN-KURTA-058',    'Coral cotton kurta'),
    ('MEN-KURTA-066',    'Navy blue kurta'),
    ('MEN-KURTA-074',    'Ivory cotton kurta'),
    ('MEN-KURTA-082',    'Rust brown kurta'),
    ('MEN-KURTA-099',    'Sky blue kurta')
  ) AS s(code, name)
  JOIN product p ON p.code = s.code
ON CONFLICT (product_id, locale) DO UPDATE SET name = EXCLUDED.name;

INSERT INTO product_category (product_id, category_id)
SELECT p.id, c.id FROM (VALUES
    ('SAREE-MATKA-045','sarees'), ('SAREE-LINEN-052','sarees'), ('SAREE-ZARI-063','sarees'),
    ('SAREE-OMBRE-071','sarees'), ('SAREE-CHIFFON-089','sarees'), ('SAREE-PALLU-096','sarees'),
    ('SAREE-EMBR-104','sarees'), ('SAREE-FUCHSIA-118','sarees'), ('SAREE-CHAMP-127','sarees'),
    ('SAREE-ROYAL-135','sarees'), ('SAREE-FLORAL-142','sarees'), ('SAREE-MINT-148','sarees'),
    ('SAREE-MAROON-156','sarees'), ('SAREE-PURPLE-163','sarees'),
    ('MEN-KURTA-058','men-kurtas'), ('MEN-KURTA-066','men-kurtas'), ('MEN-KURTA-074','men-kurtas'),
    ('MEN-KURTA-082','men-kurtas'), ('MEN-KURTA-099','men-kurtas')
  ) AS m(product_code, category_code)
  JOIN product p  ON p.code = m.product_code
  JOIN category c ON c.code = m.category_code
ON CONFLICT DO NOTHING;

-- One variant per product — every new SKU is single-colour for now.
INSERT INTO product_variant (product_id, sku, position)
SELECT p.id, p.code || '-' || upper(s.colour), 10
  FROM (VALUES
    ('SAREE-MATKA-045','gold'), ('SAREE-LINEN-052','pink'), ('SAREE-ZARI-063','red'),
    ('SAREE-OMBRE-071','purple'), ('SAREE-CHIFFON-089','green'), ('SAREE-PALLU-096','red'),
    ('SAREE-EMBR-104','emerald'), ('SAREE-FUCHSIA-118','magenta'), ('SAREE-CHAMP-127','champagne'),
    ('SAREE-ROYAL-135','royal-blue'), ('SAREE-FLORAL-142','orange'), ('SAREE-MINT-148','mint'),
    ('SAREE-MAROON-156','maroon'), ('SAREE-PURPLE-163','purple'),
    ('MEN-KURTA-058','coral'), ('MEN-KURTA-066','navy-blue'), ('MEN-KURTA-074','ivory'),
    ('MEN-KURTA-082','rust'), ('MEN-KURTA-099','sky-blue')
  ) AS s(code, colour)
  JOIN product p ON p.code = s.code
ON CONFLICT (sku) DO NOTHING;

INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, va.id, vav.id
  FROM product_variant pv
  JOIN product p ON p.id = pv.product_id
  JOIN variant_axis va ON va.code = 'color'
  JOIN variant_axis_value vav
    ON vav.axis_id = va.id
   AND upper(replace(vav.code, '-', '')) = replace(substring(pv.sku from length(p.code) + 2), '-', '')
 WHERE p.code IN ('SAREE-MATKA-045','SAREE-LINEN-052','SAREE-ZARI-063','SAREE-OMBRE-071',
                   'SAREE-CHIFFON-089','SAREE-PALLU-096','SAREE-EMBR-104','SAREE-FUCHSIA-118',
                   'SAREE-CHAMP-127','SAREE-ROYAL-135','SAREE-FLORAL-142','SAREE-MINT-148',
                   'SAREE-MAROON-156','SAREE-PURPLE-163',
                   'MEN-KURTA-058','MEN-KURTA-066','MEN-KURTA-074','MEN-KURTA-082','MEN-KURTA-099')
ON CONFLICT DO NOTHING;

INSERT INTO price_row (product_id, currency, amount, mrp)
SELECT p.id, 'INR', s.price, s.mrp
  FROM (VALUES
    ('SAREE-MATKA-045',3499,5999), ('SAREE-LINEN-052',2199,3499), ('SAREE-ZARI-063',2999,4999),
    ('SAREE-OMBRE-071',3299,5499), ('SAREE-CHIFFON-089',2799,4499), ('SAREE-PALLU-096',2899,4699),
    ('SAREE-EMBR-104',3199,5299), ('SAREE-FUCHSIA-118',2999,4999), ('SAREE-CHAMP-127',3799,6499),
    ('SAREE-ROYAL-135',3499,5999), ('SAREE-FLORAL-142',2699,4399), ('SAREE-MINT-148',2699,4399),
    ('SAREE-MAROON-156',2999,4999), ('SAREE-PURPLE-163',3199,5299),
    ('MEN-KURTA-058',1499,2399), ('MEN-KURTA-066',1599,2599), ('MEN-KURTA-074',1399,2199),
    ('MEN-KURTA-082',1499,2399), ('MEN-KURTA-099',1399,2199)
  ) AS s(code, price, mrp)
  JOIN product p ON p.code = s.code
 WHERE NOT EXISTS (SELECT 1 FROM price_row pr WHERE pr.product_id = p.id);

INSERT INTO product_store (product_id, store_id, visible, published_at)
SELECT p.id, st.id, true, now()
  FROM product p CROSS JOIN store st
 WHERE st.code = 'IN-WEB'
   AND p.code IN ('SAREE-MATKA-045','SAREE-LINEN-052','SAREE-ZARI-063','SAREE-OMBRE-071',
                   'SAREE-CHIFFON-089','SAREE-PALLU-096','SAREE-EMBR-104','SAREE-FUCHSIA-118',
                   'SAREE-CHAMP-127','SAREE-ROYAL-135','SAREE-FLORAL-142','SAREE-MINT-148',
                   'SAREE-MAROON-156','SAREE-PURPLE-163',
                   'MEN-KURTA-058','MEN-KURTA-066','MEN-KURTA-074','MEN-KURTA-082','MEN-KURTA-099')
ON CONFLICT (product_id, store_id) DO UPDATE SET visible = true;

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

-- Country of origin: same Legal Metrology compliance field every product carries.
INSERT INTO product_attribute_value (product_id, attribute_id, string_value, locale, position)
SELECT p.id, d.id, 'India', NULL, 0
  FROM product p, attribute_definition d
 WHERE d.code = 'country'
   AND p.code IN ('SAREE-MATKA-045','SAREE-LINEN-052','SAREE-ZARI-063','SAREE-OMBRE-071',
                   'SAREE-CHIFFON-089','SAREE-PALLU-096','SAREE-EMBR-104','SAREE-FUCHSIA-118',
                   'SAREE-CHAMP-127','SAREE-ROYAL-135','SAREE-FLORAL-142','SAREE-MINT-148',
                   'SAREE-MAROON-156','SAREE-PURPLE-163',
                   'MEN-KURTA-058','MEN-KURTA-066','MEN-KURTA-074','MEN-KURTA-082','MEN-KURTA-099')
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------- copy
UPDATE product_translation t SET summary = v.summary, description = v.description
  FROM (VALUES
    ('SAREE-MATKA-045',
     'Handloom matka silk with a soft slub texture, worn here with a contrast red blouse.',
     'Matka is spun from waste mulberry silk, which is what gives it that dry, slightly uneven hand rather than the slick finish of reeled silk. The gold ground catches light without shining, so it reads as festive without trying to.'),
    ('SAREE-LINEN-052',
     'Sheer linen saree in a hand block-printed floral, light enough for daytime.',
     'Linen''s open weave is what makes this saree breathe, and also why the print sits close to the surface rather than sinking into the cloth. The floral repeat runs the full length of the pallu, so no two drapes show quite the same arrangement of the pattern.'),
    ('SAREE-ZARI-063',
     'Silk saree in a clear red with a woven gold zari border.',
     'The zari border is woven in rather than stitched on, so it doesn''t stiffen or peel with wear. A red this saturated reads as festive on its own, without needing the border to do the work.'),
    ('SAREE-OMBRE-071',
     'Silk saree fading from deep plum to rose across the drape.',
     'The gradient runs along the warp, so the colour shift happens gradually across the length of the saree rather than in a hard band. Pairs equally well with a matching or contrasting blouse.'),
    ('SAREE-CHIFFON-089',
     'Sheer chiffon saree shifting from white to green through the pallu.',
     'Chiffon''s light weight is what lets the gradient move the way it does when the pallu is thrown over the shoulder — a heavier fabric would hold the fold and lose the effect. Best treated gently: chiffon shows every snag.'),
    ('SAREE-PALLU-096',
     'Silk saree in red with a contrasting green pallu and border.',
     'The colour-blocked pallu is woven separately and joined at the border, a construction that keeps both colours saturated rather than letting one bleed into the other at the seam.'),
    ('SAREE-EMBR-104',
     'Sheer emerald saree with embroidery scattered across the drape.',
     'The embroidery is placed rather than repeated as an allover pattern, so the density changes as the saree is draped — denser through the pallu, sparser through the body. Organza base, so it holds its shape without added stiffening.'),
    ('SAREE-FUCHSIA-118',
     'Silk saree in magenta with a white pallu and gold border.',
     'The magenta is solid through the body and stops cleanly at the pallu, which is where the white takes over — a construction more common in handloom weaving than in printed silk, and part of why the two colours stay this crisp against each other.'),
    ('SAREE-CHAMP-127',
     'Champagne silk saree with a woven gold border, quietly formal.',
     'Champagne sits between gold and ivory, which is what makes it easier to wear than a full gold zari saree while still reading as occasion-appropriate. The border is the only real ornament, so the saree leans on the drape rather than the print.'),
    ('SAREE-ROYAL-135',
     'Royal blue silk saree with a red underlayer at the hem.',
     'The red shows only at the hem and in flashes as the saree moves, which is a deliberate restraint — most of the drape stays a single, deep blue. Comes with a matching blouse piece.'),
    ('SAREE-FLORAL-142',
     'Orange saree with a hand-painted purple floral border and pallu.',
     'The floral work is concentrated on the pallu and border rather than scattered across the body, so the saree reads as a solid orange in the drape and only shows its detail when the pallu is arranged forward.'),
    ('SAREE-MINT-148',
     'Mint saree with a geometric printed pallu in contrast colours.',
     'The body stays a plain mint so the printed pallu — dense with triangles and diamonds in red, blue and mustard — has somewhere quiet to land. A saree built around one deliberate focal point rather than a repeat.'),
    ('SAREE-MAROON-156',
     'Maroon silk saree with a woven gold border, worn with a teal blouse.',
     'A deep, single-tone maroon that takes its formality from the weight of the silk rather than from embellishment. The gold border is narrow, which keeps the saree from reading as bridal.'),
    ('SAREE-PURPLE-163',
     'Purple silk saree with a blue and gold striped pallu.',
     'The stripe pattern is confined to the pallu, woven in blue and gold against the purple ground, while the body stays a plain, deep purple. A saree that photographs as one colour and reveals the second only in the drape.'),
    ('MEN-KURTA-058',
     'Solid coral cotton kurta, straight cut.',
     'A plain-weave cotton in a coral bright enough to stand on its own at a festive event without needing a print. Straight through the body, in-seam side slits, worn here with matching trousers.'),
    ('MEN-KURTA-066',
     'Navy kurta with a mandarin collar, half placket.',
     'A single dark neutral in a mandarin-collar silhouette, cut to sit as easily under a jacket as on its own. The kind of kurta bought for repeat wear rather than a single event.'),
    ('MEN-KURTA-074',
     'Ivory cotton kurta, straight cut with a mandarin collar.',
     'A pale neutral that reads as formal without the starkness of pure white, in a lightweight cotton suited to a long day of events. Pairs equally well with churidar or straight trousers.'),
    ('MEN-KURTA-082',
     'Rust-brown kurta with a mandarin collar, straight fit.',
     'An earthy alternative to the more common navy or black, in a straight silhouette that layers cleanly under a nehru jacket. The colour reads warmer in daylight than indoors.'),
    ('MEN-KURTA-099',
     'Sky blue kurta, straight cut, half placket.',
     'A lighter, cooler blue than navy, in a straight cut that works as easily for daytime festivities as evening ones.')
  ) AS v(code, summary, description)
  JOIN product p ON p.code = v.code
 WHERE t.product_id = p.id AND t.locale = 'en-IN';

-- ---------------------------------------------------------------------- media
CREATE TEMP TABLE new_seed_media (product_code TEXT, swatch TEXT, grid_key TEXT, zoom_key TEXT,
                                   grid_w INT, grid_h INT, zoom_w INT, zoom_h INT);
INSERT INTO new_seed_media VALUES
    ('SAREE-MATKA-045','gold','catalog/saree-matka-045-gold-grid.jpg','catalog/saree-matka-045-gold-zoom.jpg',400,600,800,1200),
    ('SAREE-LINEN-052','pink','catalog/saree-linen-052-pink-grid.jpg','catalog/saree-linen-052-pink-zoom.jpg',400,600,800,1200),
    ('SAREE-ZARI-063','red','catalog/saree-zari-063-red-grid.jpg','catalog/saree-zari-063-red-zoom.jpg',400,600,800,1200),
    ('SAREE-OMBRE-071','purple','catalog/saree-ombre-071-purple-grid.jpg','catalog/saree-ombre-071-purple-zoom.jpg',400,600,800,1200),
    ('SAREE-CHIFFON-089','green','catalog/saree-chiffon-089-green-grid.jpg','catalog/saree-chiffon-089-green-zoom.jpg',400,600,800,1200),
    ('SAREE-PALLU-096','red','catalog/saree-pallu-096-red-grid.jpg','catalog/saree-pallu-096-red-zoom.jpg',400,600,800,1200),
    ('SAREE-EMBR-104','emerald','catalog/saree-embr-104-emerald-grid.jpg','catalog/saree-embr-104-emerald-zoom.jpg',400,600,800,1200),
    ('SAREE-FUCHSIA-118','magenta','catalog/saree-fuchsia-118-magenta-grid.jpg','catalog/saree-fuchsia-118-magenta-zoom.jpg',400,600,800,1200),
    ('SAREE-CHAMP-127','champagne','catalog/saree-champ-127-champagne-grid.jpg','catalog/saree-champ-127-champagne-zoom.jpg',400,600,800,1200),
    ('SAREE-ROYAL-135','royal-blue','catalog/saree-royal-135-royal-blue-grid.jpg','catalog/saree-royal-135-royal-blue-zoom.jpg',400,600,800,1200),
    ('SAREE-FLORAL-142','orange','catalog/saree-floral-142-orange-grid.jpg','catalog/saree-floral-142-orange-zoom.jpg',173,600,347,1200),
    ('SAREE-MINT-148','mint','catalog/saree-mint-148-mint-grid.jpg','catalog/saree-mint-148-mint-zoom.jpg',218,600,435,1200),
    ('SAREE-MAROON-156','maroon','catalog/saree-maroon-156-maroon-grid.jpg','catalog/saree-maroon-156-maroon-zoom.jpg',116,600,231,1200),
    ('SAREE-PURPLE-163','purple','catalog/saree-purple-163-purple-grid.jpg','catalog/saree-purple-163-purple-zoom.jpg',129,600,258,1200),
    ('MEN-KURTA-058','coral','catalog/men-kurta-058-coral-grid.jpg','catalog/men-kurta-058-coral-zoom.jpg',400,600,800,1200),
    ('MEN-KURTA-066','navy-blue','catalog/men-kurta-066-navy-blue-grid.jpg','catalog/men-kurta-066-navy-blue-zoom.jpg',400,600,800,1200),
    ('MEN-KURTA-074','ivory','catalog/men-kurta-074-ivory-grid.jpg','catalog/men-kurta-074-ivory-zoom.jpg',400,600,800,1200),
    ('MEN-KURTA-082','rust','catalog/men-kurta-082-rust-grid.jpg','catalog/men-kurta-082-rust-zoom.jpg',400,600,800,1200),
    ('MEN-KURTA-099','sky-blue','catalog/men-kurta-099-sky-blue-grid.jpg','catalog/men-kurta-099-sky-blue-zoom.jpg',400,600,800,1200);

INSERT INTO media (storage_key, mime_type, width, height)
SELECT sm.grid_key, 'image/jpeg', sm.grid_w, sm.grid_h FROM new_seed_media sm
 WHERE NOT EXISTS (SELECT 1 FROM media m WHERE m.storage_key = sm.grid_key);

INSERT INTO media_rendition (media_id, format, storage_key, width, height)
SELECT m.id, 'grid', sm.grid_key, sm.grid_w, sm.grid_h
  FROM new_seed_media sm JOIN media m ON m.storage_key = sm.grid_key
ON CONFLICT (media_id, format) DO NOTHING;

INSERT INTO media_rendition (media_id, format, storage_key, width, height)
SELECT m.id, 'zoom', sm.zoom_key, sm.zoom_w, sm.zoom_h
  FROM new_seed_media sm JOIN media m ON m.storage_key = sm.grid_key
ON CONFLICT (media_id, format) DO NOTHING;

INSERT INTO product_media (product_id, variant_id, media_id, usage, position)
SELECT p.id, pv.id, m.id, 'GALLERY', 0
  FROM new_seed_media sm
  JOIN product p ON p.code = sm.product_code
  JOIN media m ON m.storage_key = sm.grid_key
  JOIN product_variant pv ON pv.product_id = p.id
  JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
  JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id AND vav.code = sm.swatch
  JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
 WHERE NOT EXISTS (SELECT 1 FROM product_media pm
                    WHERE pm.product_id = p.id AND pm.variant_id = pv.id AND pm.media_id = m.id);

INSERT INTO product_media (product_id, variant_id, media_id, usage, position)
SELECT DISTINCT ON (p.id) p.id, NULL, m.id, 'GALLERY', 0
  FROM new_seed_media sm
  JOIN product p ON p.code = sm.product_code
  JOIN media m ON m.storage_key = sm.grid_key
 WHERE NOT EXISTS (SELECT 1 FROM product_media pm
                    WHERE pm.product_id = p.id AND pm.variant_id IS NULL)
 ORDER BY p.id, sm.swatch;
