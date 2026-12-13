-- Apparel: photography for the second wave
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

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

INSERT INTO media_asset (storage_key, mime_type, width, height)
SELECT sm.grid_key, 'image/jpeg', sm.grid_w, sm.grid_h FROM new_seed_media sm
 WHERE NOT EXISTS (SELECT 1 FROM media_asset m WHERE m.storage_key = sm.grid_key);

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'grid', sm.grid_key, sm.grid_w, sm.grid_h
  FROM new_seed_media sm JOIN media_asset m ON m.storage_key = sm.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'zoom', sm.zoom_key, sm.zoom_w, sm.zoom_h
  FROM new_seed_media sm JOIN media_asset m ON m.storage_key = sm.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT p.id, pv.id, m.id, 'GALLERY', 0
  FROM new_seed_media sm
  JOIN product p ON p.code = sm.product_code
  JOIN media_asset m ON m.storage_key = sm.grid_key
  JOIN product_variant pv ON pv.product_id = p.id
  JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
  JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id AND vav.code = sm.swatch
  JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment pm
                    WHERE pm.target_id = p.id AND pm.variant_id = pv.id AND pm.media_id = m.id);

INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT DISTINCT ON (p.id) p.id, NULL, m.id, 'GALLERY', 0
  FROM new_seed_media sm
  JOIN product p ON p.code = sm.product_code
  JOIN media_asset m ON m.storage_key = sm.grid_key
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment pm
                    WHERE pm.target_id = p.id AND pm.variant_id IS NULL)
 ORDER BY p.id, sm.swatch;

COMMIT;
