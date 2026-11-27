-- ============================================================================
-- Product imagery.
--
-- The media tables, renditions and gallery service were all built and tested,
-- but nothing ever inserted a row, so every tile and every product page fell
-- back to a grey box. These are placeholder graphics — flat colour with the
-- product name on them — not photography. They exist so the pipeline is proven
-- end to end and so a real shoot only has to replace bytes, not wiring.
--
-- Two renditions per image, because a PDP asks for 'zoom' and a grid asks for
-- 'grid', and the fallback path in Media.asset() only means something when
-- there is more than one to choose from.
-- ============================================================================

CREATE TEMP TABLE seed_media (product_code TEXT, swatch TEXT, grid_key TEXT, zoom_key TEXT);
INSERT INTO seed_media VALUES
    ('BAG-JUTE-004', 'off-white', 'catalog/bag-jute-004-off-white-grid.svg', 'catalog/bag-jute-004-off-white-zoom.svg'),
    ('DRESS-FLR-220', 'black', 'catalog/dress-flr-220-black-grid.svg', 'catalog/dress-flr-220-black-zoom.svg'),
    ('DRESS-FLR-220', 'navy-blue', 'catalog/dress-flr-220-navy-blue-grid.svg', 'catalog/dress-flr-220-navy-blue-zoom.svg'),
    ('JEWEL-OXI-031', 'black', 'catalog/jewel-oxi-031-black-grid.svg', 'catalog/jewel-oxi-031-black-zoom.svg'),
    ('KURTA-ANAR-088', 'maroon', 'catalog/kurta-anar-088-maroon-grid.svg', 'catalog/kurta-anar-088-maroon-zoom.svg'),
    ('KURTA-ANAR-088', 'mustard', 'catalog/kurta-anar-088-mustard-grid.svg', 'catalog/kurta-anar-088-mustard-zoom.svg'),
    ('KURTA-CHIK-001', 'maroon', 'catalog/kurta-chik-001-maroon-grid.svg', 'catalog/kurta-chik-001-maroon-zoom.svg'),
    ('KURTA-CHIK-001', 'navy-blue', 'catalog/kurta-chik-001-navy-blue-grid.svg', 'catalog/kurta-chik-001-navy-blue-zoom.svg'),
    ('KURTA-CHIK-001', 'off-white', 'catalog/kurta-chik-001-off-white-grid.svg', 'catalog/kurta-chik-001-off-white-zoom.svg'),
    ('KURTI-PRT-330', 'maroon', 'catalog/kurti-prt-330-maroon-grid.svg', 'catalog/kurti-prt-330-maroon-zoom.svg'),
    ('KURTI-PRT-330', 'mustard', 'catalog/kurti-prt-330-mustard-grid.svg', 'catalog/kurti-prt-330-mustard-zoom.svg'),
    ('KURTI-PRT-330', 'teal', 'catalog/kurti-prt-330-teal-grid.svg', 'catalog/kurti-prt-330-teal-zoom.svg'),
    ('MEN-KURTA-041', 'black', 'catalog/men-kurta-041-black-grid.svg', 'catalog/men-kurta-041-black-zoom.svg'),
    ('MEN-KURTA-041', 'off-white', 'catalog/men-kurta-041-off-white-grid.svg', 'catalog/men-kurta-041-off-white-zoom.svg'),
    ('MEN-SHIRT-012', 'mustard', 'catalog/men-shirt-012-mustard-grid.svg', 'catalog/men-shirt-012-mustard-zoom.svg'),
    ('MEN-SHIRT-012', 'navy-blue', 'catalog/men-shirt-012-navy-blue-grid.svg', 'catalog/men-shirt-012-navy-blue-zoom.svg'),
    ('PALAZ-SOL-077', 'black', 'catalog/palaz-sol-077-black-grid.svg', 'catalog/palaz-sol-077-black-zoom.svg'),
    ('PALAZ-SOL-077', 'navy-blue', 'catalog/palaz-sol-077-navy-blue-grid.svg', 'catalog/palaz-sol-077-navy-blue-zoom.svg'),
    ('PALAZ-SOL-077', 'off-white', 'catalog/palaz-sol-077-off-white-grid.svg', 'catalog/palaz-sol-077-off-white-zoom.svg'),
    ('SAREE-BAN-014', 'maroon', 'catalog/saree-ban-014-maroon-grid.svg', 'catalog/saree-ban-014-maroon-zoom.svg'),
    ('SAREE-BAN-014', 'teal', 'catalog/saree-ban-014-teal-grid.svg', 'catalog/saree-ban-014-teal-zoom.svg'),
    ('SAREE-CHAN-020', 'mustard', 'catalog/saree-chan-020-mustard-grid.svg', 'catalog/saree-chan-020-mustard-zoom.svg'),
    ('SAREE-CHAN-020', 'off-white', 'catalog/saree-chan-020-off-white-grid.svg', 'catalog/saree-chan-020-off-white-zoom.svg'),
    ('TOP-EMB-155', 'off-white', 'catalog/top-emb-155-off-white-grid.svg', 'catalog/top-emb-155-off-white-zoom.svg'),
    ('TOP-EMB-155', 'teal', 'catalog/top-emb-155-teal-grid.svg', 'catalog/top-emb-155-teal-zoom.svg');

-- One media row per colourway, keyed by the grid rendition's object key.
INSERT INTO media_asset (storage_key, mime_type, width, height)
SELECT sm.grid_key, 'image/svg+xml', 600, 800 FROM seed_media sm
 WHERE NOT EXISTS (SELECT 1 FROM media_asset m WHERE m.storage_key = sm.grid_key);

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'grid', sm.grid_key, 600, 800 FROM seed_media sm JOIN media_asset m ON m.storage_key = sm.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'zoom', sm.zoom_key, 1200, 1600 FROM seed_media sm JOIN media_asset m ON m.storage_key = sm.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

-- Attach to the matching variant, so picking a colour swaps the picture rather
-- than leaving the navy kurta beside a photo of the maroon one.
INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT p.id, pv.id, m.id, 'GALLERY', 0
  FROM seed_media sm
  JOIN product p ON p.code = sm.product_code
  JOIN media_asset m ON m.storage_key = sm.grid_key
  JOIN product_variant pv ON pv.product_id = p.id
  JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
  JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id AND vav.code = sm.swatch
  JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment pm
                    WHERE pm.target_id = p.id AND pm.variant_id = pv.id AND pm.media_id = m.id);

-- And a style-level image, which is what a listing tile reads: media_assignment
-- with a NULL variant. 'GALLERY' rather than a PRIMARY usage — the schema's
-- usages are GALLERY, THUMBNAIL and SWATCH, and position 0 on the style row is
-- already how "first" is expressed. The first colourway by swatch name wins so
-- the choice is stable rather than arbitrary.
INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT DISTINCT ON (p.id) p.id, NULL, m.id, 'GALLERY', 0
  FROM seed_media sm
  JOIN product p ON p.code = sm.product_code
  JOIN media_asset m ON m.storage_key = sm.grid_key
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment pm
                    WHERE pm.target_id = p.id AND pm.variant_id IS NULL)
 ORDER BY p.id, sm.swatch;
