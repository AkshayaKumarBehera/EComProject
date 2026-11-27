-- ============================================================================
-- Additional gallery frames for the four sarees whose only prior photo was a
-- single crop from a shared group shot (SAREE-FLORAL-142, SAREE-MINT-148,
-- SAREE-MAROON-156, SAREE-PURPLE-163). More usable frames were found in the
-- same CHARAKHA sequences and cropped to isolate each garment.
-- ============================================================================

CREATE TEMP TABLE more_media (product_code TEXT, swatch TEXT, grid_key TEXT, zoom_key TEXT,
                               grid_w INT, grid_h INT, zoom_w INT, zoom_h INT, position INT);
INSERT INTO more_media VALUES
    ('SAREE-FLORAL-142','orange','catalog/saree-floral-142-orange-2-grid.jpg','catalog/saree-floral-142-orange-2-zoom.jpg',200,600,400,1200,1),
    ('SAREE-FLORAL-142','orange','catalog/saree-floral-142-orange-3-grid.jpg','catalog/saree-floral-142-orange-3-zoom.jpg',192,600,384,1200,2),
    ('SAREE-FLORAL-142','orange','catalog/saree-floral-142-orange-4-grid.jpg','catalog/saree-floral-142-orange-4-zoom.jpg',414,600,828,1200,3),
    ('SAREE-FLORAL-142','orange','catalog/saree-floral-142-orange-5-grid.jpg','catalog/saree-floral-142-orange-5-zoom.jpg',200,600,400,1200,4),
    ('SAREE-MINT-148','mint','catalog/saree-mint-148-mint-2-grid.jpg','catalog/saree-mint-148-mint-2-zoom.jpg',171,600,343,1200,1),
    ('SAREE-MINT-148','mint','catalog/saree-mint-148-mint-3-grid.jpg','catalog/saree-mint-148-mint-3-zoom.jpg',176,600,352,1200,2),
    ('SAREE-MINT-148','mint','catalog/saree-mint-148-mint-4-grid.jpg','catalog/saree-mint-148-mint-4-zoom.jpg',192,600,384,1200,3),
    ('SAREE-MINT-148','mint','catalog/saree-mint-148-mint-5-grid.jpg','catalog/saree-mint-148-mint-5-zoom.jpg',342,600,684,1200,4),
    ('SAREE-MAROON-156','maroon','catalog/saree-maroon-156-maroon-2-grid.jpg','catalog/saree-maroon-156-maroon-2-zoom.jpg',285,600,571,1200,1),
    ('SAREE-MAROON-156','maroon','catalog/saree-maroon-156-maroon-3-grid.jpg','catalog/saree-maroon-156-maroon-3-zoom.jpg',306,600,612,1200,2),
    ('SAREE-PURPLE-163','purple','catalog/saree-purple-163-purple-2-grid.jpg','catalog/saree-purple-163-purple-2-zoom.jpg',151,600,303,1200,1),
    ('SAREE-PURPLE-163','purple','catalog/saree-purple-163-purple-3-grid.jpg','catalog/saree-purple-163-purple-3-zoom.jpg',269,600,538,1200,2),
    ('SAREE-PURPLE-163','purple','catalog/saree-purple-163-purple-4-grid.jpg','catalog/saree-purple-163-purple-4-zoom.jpg',306,600,612,1200,3);

INSERT INTO media_asset (storage_key, mime_type, width, height)
SELECT mm.grid_key, 'image/jpeg', mm.grid_w, mm.grid_h FROM more_media mm
 WHERE NOT EXISTS (SELECT 1 FROM media_asset m WHERE m.storage_key = mm.grid_key);

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'grid', mm.grid_key, mm.grid_w, mm.grid_h
  FROM more_media mm JOIN media_asset m ON m.storage_key = mm.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'zoom', mm.zoom_key, mm.zoom_w, mm.zoom_h
  FROM more_media mm JOIN media_asset m ON m.storage_key = mm.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT p.id, pv.id, m.id, 'GALLERY', mm.position
  FROM more_media mm
  JOIN product p ON p.code = mm.product_code
  JOIN media_asset m ON m.storage_key = mm.grid_key
  JOIN product_variant pv ON pv.product_id = p.id
  JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
  JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id AND vav.code = mm.swatch
  JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment pm
                    WHERE pm.target_id = p.id AND pm.variant_id = pv.id AND pm.media_id = m.id);
