-- ============================================================================
-- Additional gallery frames (4-6 per product) for the 19 new products, plus
-- COMPLETE_THE_LOOK cross-references and seed reviews so the rating badge and
-- recommendation rail have real data to show.
-- ============================================================================

CREATE TEMP TABLE extra_media (product_code TEXT, swatch TEXT, grid_key TEXT, zoom_key TEXT,
                                grid_w INT, grid_h INT, zoom_w INT, zoom_h INT, position INT);
INSERT INTO extra_media VALUES
    ('SAREE-MATKA-045','gold','catalog/saree-matka-045-gold-2-grid.jpg','catalog/saree-matka-045-gold-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-MATKA-045','gold','catalog/saree-matka-045-gold-3-grid.jpg','catalog/saree-matka-045-gold-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-MATKA-045','gold','catalog/saree-matka-045-gold-4-grid.jpg','catalog/saree-matka-045-gold-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-MATKA-045','gold','catalog/saree-matka-045-gold-5-grid.jpg','catalog/saree-matka-045-gold-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-LINEN-052','pink','catalog/saree-linen-052-pink-2-grid.jpg','catalog/saree-linen-052-pink-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-LINEN-052','pink','catalog/saree-linen-052-pink-3-grid.jpg','catalog/saree-linen-052-pink-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-LINEN-052','pink','catalog/saree-linen-052-pink-4-grid.jpg','catalog/saree-linen-052-pink-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-LINEN-052','pink','catalog/saree-linen-052-pink-5-grid.jpg','catalog/saree-linen-052-pink-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-ZARI-063','red','catalog/saree-zari-063-red-2-grid.jpg','catalog/saree-zari-063-red-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-ZARI-063','red','catalog/saree-zari-063-red-3-grid.jpg','catalog/saree-zari-063-red-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-ZARI-063','red','catalog/saree-zari-063-red-4-grid.jpg','catalog/saree-zari-063-red-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-ZARI-063','red','catalog/saree-zari-063-red-5-grid.jpg','catalog/saree-zari-063-red-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-OMBRE-071','purple','catalog/saree-ombre-071-purple-2-grid.jpg','catalog/saree-ombre-071-purple-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-OMBRE-071','purple','catalog/saree-ombre-071-purple-3-grid.jpg','catalog/saree-ombre-071-purple-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-OMBRE-071','purple','catalog/saree-ombre-071-purple-4-grid.jpg','catalog/saree-ombre-071-purple-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-OMBRE-071','purple','catalog/saree-ombre-071-purple-5-grid.jpg','catalog/saree-ombre-071-purple-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-CHIFFON-089','green','catalog/saree-chiffon-089-green-2-grid.jpg','catalog/saree-chiffon-089-green-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-CHIFFON-089','green','catalog/saree-chiffon-089-green-3-grid.jpg','catalog/saree-chiffon-089-green-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-CHIFFON-089','green','catalog/saree-chiffon-089-green-4-grid.jpg','catalog/saree-chiffon-089-green-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-CHIFFON-089','green','catalog/saree-chiffon-089-green-5-grid.jpg','catalog/saree-chiffon-089-green-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-PALLU-096','red','catalog/saree-pallu-096-red-2-grid.jpg','catalog/saree-pallu-096-red-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-PALLU-096','red','catalog/saree-pallu-096-red-3-grid.jpg','catalog/saree-pallu-096-red-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-PALLU-096','red','catalog/saree-pallu-096-red-4-grid.jpg','catalog/saree-pallu-096-red-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-PALLU-096','red','catalog/saree-pallu-096-red-5-grid.jpg','catalog/saree-pallu-096-red-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-EMBR-104','emerald','catalog/saree-embr-104-emerald-2-grid.jpg','catalog/saree-embr-104-emerald-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-EMBR-104','emerald','catalog/saree-embr-104-emerald-3-grid.jpg','catalog/saree-embr-104-emerald-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-EMBR-104','emerald','catalog/saree-embr-104-emerald-4-grid.jpg','catalog/saree-embr-104-emerald-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-EMBR-104','emerald','catalog/saree-embr-104-emerald-5-grid.jpg','catalog/saree-embr-104-emerald-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-FUCHSIA-118','magenta','catalog/saree-fuchsia-118-magenta-2-grid.jpg','catalog/saree-fuchsia-118-magenta-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-FUCHSIA-118','magenta','catalog/saree-fuchsia-118-magenta-3-grid.jpg','catalog/saree-fuchsia-118-magenta-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-FUCHSIA-118','magenta','catalog/saree-fuchsia-118-magenta-4-grid.jpg','catalog/saree-fuchsia-118-magenta-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-FUCHSIA-118','magenta','catalog/saree-fuchsia-118-magenta-5-grid.jpg','catalog/saree-fuchsia-118-magenta-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-CHAMP-127','champagne','catalog/saree-champ-127-champagne-2-grid.jpg','catalog/saree-champ-127-champagne-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-CHAMP-127','champagne','catalog/saree-champ-127-champagne-3-grid.jpg','catalog/saree-champ-127-champagne-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-CHAMP-127','champagne','catalog/saree-champ-127-champagne-4-grid.jpg','catalog/saree-champ-127-champagne-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-CHAMP-127','champagne','catalog/saree-champ-127-champagne-5-grid.jpg','catalog/saree-champ-127-champagne-5-zoom.jpg',400,600,800,1200,4),
    ('SAREE-ROYAL-135','royal-blue','catalog/saree-royal-135-royal-blue-2-grid.jpg','catalog/saree-royal-135-royal-blue-2-zoom.jpg',400,600,800,1200,1),
    ('SAREE-ROYAL-135','royal-blue','catalog/saree-royal-135-royal-blue-3-grid.jpg','catalog/saree-royal-135-royal-blue-3-zoom.jpg',400,600,800,1200,2),
    ('SAREE-ROYAL-135','royal-blue','catalog/saree-royal-135-royal-blue-4-grid.jpg','catalog/saree-royal-135-royal-blue-4-zoom.jpg',400,600,800,1200,3),
    ('SAREE-ROYAL-135','royal-blue','catalog/saree-royal-135-royal-blue-5-grid.jpg','catalog/saree-royal-135-royal-blue-5-zoom.jpg',400,600,800,1200,4),
    ('MEN-KURTA-058','coral','catalog/men-kurta-058-coral-2-grid.jpg','catalog/men-kurta-058-coral-2-zoom.jpg',400,600,800,1200,1),
    ('MEN-KURTA-058','coral','catalog/men-kurta-058-coral-3-grid.jpg','catalog/men-kurta-058-coral-3-zoom.jpg',400,600,800,1200,2),
    ('MEN-KURTA-058','coral','catalog/men-kurta-058-coral-4-grid.jpg','catalog/men-kurta-058-coral-4-zoom.jpg',400,600,800,1200,3),
    ('MEN-KURTA-058','coral','catalog/men-kurta-058-coral-5-grid.jpg','catalog/men-kurta-058-coral-5-zoom.jpg',400,600,800,1200,4),
    ('MEN-KURTA-066','navy-blue','catalog/men-kurta-066-navy-blue-2-grid.jpg','catalog/men-kurta-066-navy-blue-2-zoom.jpg',400,600,800,1200,1),
    ('MEN-KURTA-066','navy-blue','catalog/men-kurta-066-navy-blue-3-grid.jpg','catalog/men-kurta-066-navy-blue-3-zoom.jpg',400,600,800,1200,2),
    ('MEN-KURTA-066','navy-blue','catalog/men-kurta-066-navy-blue-4-grid.jpg','catalog/men-kurta-066-navy-blue-4-zoom.jpg',400,600,800,1200,3),
    ('MEN-KURTA-066','navy-blue','catalog/men-kurta-066-navy-blue-5-grid.jpg','catalog/men-kurta-066-navy-blue-5-zoom.jpg',400,600,800,1200,4),
    ('MEN-KURTA-074','ivory','catalog/men-kurta-074-ivory-2-grid.jpg','catalog/men-kurta-074-ivory-2-zoom.jpg',400,600,800,1200,1),
    ('MEN-KURTA-074','ivory','catalog/men-kurta-074-ivory-3-grid.jpg','catalog/men-kurta-074-ivory-3-zoom.jpg',400,600,800,1200,2),
    ('MEN-KURTA-074','ivory','catalog/men-kurta-074-ivory-4-grid.jpg','catalog/men-kurta-074-ivory-4-zoom.jpg',400,600,800,1200,3),
    ('MEN-KURTA-074','ivory','catalog/men-kurta-074-ivory-5-grid.jpg','catalog/men-kurta-074-ivory-5-zoom.jpg',400,600,800,1200,4),
    ('MEN-KURTA-082','rust','catalog/men-kurta-082-rust-2-grid.jpg','catalog/men-kurta-082-rust-2-zoom.jpg',400,600,800,1200,1),
    ('MEN-KURTA-082','rust','catalog/men-kurta-082-rust-3-grid.jpg','catalog/men-kurta-082-rust-3-zoom.jpg',400,600,800,1200,2),
    ('MEN-KURTA-082','rust','catalog/men-kurta-082-rust-4-grid.jpg','catalog/men-kurta-082-rust-4-zoom.jpg',400,600,800,1200,3),
    ('MEN-KURTA-082','rust','catalog/men-kurta-082-rust-5-grid.jpg','catalog/men-kurta-082-rust-5-zoom.jpg',400,600,800,1200,4),
    ('MEN-KURTA-099','sky-blue','catalog/men-kurta-099-sky-blue-2-grid.jpg','catalog/men-kurta-099-sky-blue-2-zoom.jpg',378,600,755,1200,1),
    ('MEN-KURTA-099','sky-blue','catalog/men-kurta-099-sky-blue-3-grid.jpg','catalog/men-kurta-099-sky-blue-3-zoom.jpg',400,600,800,1200,2),
    ('MEN-KURTA-099','sky-blue','catalog/men-kurta-099-sky-blue-4-grid.jpg','catalog/men-kurta-099-sky-blue-4-zoom.jpg',386,600,773,1200,3);

INSERT INTO media_asset (storage_key, mime_type, width, height)
SELECT em.grid_key, 'image/jpeg', em.grid_w, em.grid_h FROM extra_media em
 WHERE NOT EXISTS (SELECT 1 FROM media_asset m WHERE m.storage_key = em.grid_key);

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'grid', em.grid_key, em.grid_w, em.grid_h
  FROM extra_media em JOIN media_asset m ON m.storage_key = em.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_variant (media_id, variant_name, storage_key, width, height)
SELECT m.id, 'zoom', em.zoom_key, em.zoom_w, em.zoom_h
  FROM extra_media em JOIN media_asset m ON m.storage_key = em.grid_key
ON CONFLICT (media_id, variant_name) DO NOTHING;

INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT p.id, pv.id, m.id, 'GALLERY', em.position
  FROM extra_media em
  JOIN product p ON p.code = em.product_code
  JOIN media_asset m ON m.storage_key = em.grid_key
  JOIN product_variant pv ON pv.product_id = p.id
  JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
  JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id AND vav.code = em.swatch
  JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment pm
                    WHERE pm.target_id = p.id AND pm.variant_id = pv.id AND pm.media_id = m.id);
