-- ============================================================================
-- Size variants.
--
-- The 'size' axis and its full vocabulary (S..XXL, FREE-SIZE, footwear and UK
-- dress scales) already existed in variant_axis_value — nothing in the
-- catalogue had ever been linked to it. Sarees get a single FREE-SIZE tag on
-- their existing variant (unstitched fabric has no fitted size). Every other
-- apparel product gets real S/M/L/XL/XXL variants: the existing single-colour
-- variant becomes its M, and four new variants are generated per colour for
-- the other four sizes. Bags and jewellery are deliberately excluded —
-- clothing sizes do not apply to them.
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
--
-- NOT split by concern, unlike the rest of this seed. It writes variants
-- (catalog), stock and media_assignment, but all three read `new_size_variants` —
-- a TEMP TABLE derived at the top of this file, which lives only for the
-- session that creates it. Splitting the file would mean either repeating that
-- derivation in three places or materialising a real table to carry it between
-- them; both trade a working, verified file for a subtle one. It stays here
-- because generating the variants is what it is fundamentally for.
-- ============================================================================

-- ------------------------------------------------------------------ sarees
INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, va.id, vav.id
  FROM product_variant pv
  JOIN product p ON p.id = pv.product_id
  JOIN product_category pc ON pc.product_id = p.id
  JOIN category c ON c.id = pc.category_id AND c.code = 'sarees'
  JOIN variant_axis va ON va.code = 'size'
  JOIN variant_axis_value vav ON vav.axis_id = va.id AND vav.code = 'FREE-SIZE'
ON CONFLICT DO NOTHING;

-- ------------------------------------------------------ apparel: existing = M
WITH apparel(code) AS (VALUES
    ('KURTA-CHIK-001'), ('KURTA-ANAR-088'), ('KURTI-PRT-330'), ('DRESS-FLR-220'),
    ('TOP-EMB-155'), ('PALAZ-SOL-077'), ('MEN-KURTA-041'), ('MEN-SHIRT-012'),
    ('MEN-KURTA-058'), ('MEN-KURTA-066'), ('MEN-KURTA-074'), ('MEN-KURTA-082'), ('MEN-KURTA-099')
)
INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, va.id, vav.id
  FROM product_variant pv
  JOIN product p ON p.id = pv.product_id
  JOIN apparel a ON a.code = p.code
  JOIN variant_axis va ON va.code = 'size'
  JOIN variant_axis_value vav ON vav.axis_id = va.id AND vav.code = 'M'
ON CONFLICT DO NOTHING;

-- ------------------------------------------------- apparel: four new sizes
-- Each existing colour variant spawns S/L/XL/XXL siblings that share its
-- colour and carry a new size — everything else about the SKU (price at the
-- style level, gallery falling back to the style-level image) already applies
-- to a variant with no rows of its own.
CREATE TEMP TABLE new_size_variants AS
WITH apparel(code) AS (VALUES
    ('KURTA-CHIK-001'), ('KURTA-ANAR-088'), ('KURTI-PRT-330'), ('DRESS-FLR-220'),
    ('TOP-EMB-155'), ('PALAZ-SOL-077'), ('MEN-KURTA-041'), ('MEN-SHIRT-012'),
    ('MEN-KURTA-058'), ('MEN-KURTA-066'), ('MEN-KURTA-074'), ('MEN-KURTA-082'), ('MEN-KURTA-099')
),
sizes(code, pos_offset) AS (VALUES ('S', -2), ('L', 2), ('XL', 4), ('XXL', 6)),
existing AS (
    SELECT pv.id AS existing_variant_id, pv.product_id, pv.sku AS existing_sku,
           pv.position AS existing_position, pvav.axis_value_id AS colour_value_id
      FROM product_variant pv
      JOIN product p ON p.id = pv.product_id
      JOIN apparel a ON a.code = p.code
      JOIN product_variant_axis_value pvav ON pvav.variant_id = pv.id
      JOIN variant_axis_value vav ON vav.id = pvav.axis_value_id
      JOIN variant_axis va ON va.id = vav.axis_id AND va.code = 'color'
)
SELECT e.existing_variant_id, e.product_id, e.existing_sku || '-' || s.code AS new_sku,
       e.existing_position + s.pos_offset AS new_position,
       e.colour_value_id, s.code AS size_code
  FROM existing e CROSS JOIN sizes s;

INSERT INTO product_variant (product_id, sku, position)
SELECT product_id, new_sku, new_position FROM new_size_variants
ON CONFLICT (sku) DO NOTHING;

-- Colour, copied from the source variant.
INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, va.id, nsv.colour_value_id
  FROM new_size_variants nsv
  JOIN product_variant pv ON pv.sku = nsv.new_sku
  JOIN variant_axis va ON va.code = 'color'
ON CONFLICT DO NOTHING;

-- Size, the new dimension.
INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, va.id, vav.id
  FROM new_size_variants nsv
  JOIN product_variant pv ON pv.sku = nsv.new_sku
  JOIN variant_axis va ON va.code = 'size'
  JOIN variant_axis_value vav ON vav.axis_id = va.id AND vav.code = nsv.size_code
ON CONFLICT DO NOTHING;

-- Stock, so a new size is actually sellable rather than showing sold out.
INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)
SELECT pv.id, w.id, 10
  FROM new_size_variants nsv
  JOIN product_variant pv ON pv.sku = nsv.new_sku
  CROSS JOIN warehouse w
 WHERE w.code = 'KOL-DC'
ON CONFLICT (variant_id, warehouse_id) DO NOTHING;

-- The colour photo, copied from the source variant. Without this, choosing
-- "Maroon, L" would find no image attached to that exact new variant and fall
-- back to the style-level default — which is a different colour entirely on
-- every multi-colour product here. A new size must show the same picture its
-- same-coloured sibling already does.
INSERT INTO media_assignment (target_id, variant_id, media_id, usage, position)
SELECT nsv.product_id, pv2.id, pm.media_id, pm.usage, pm.position
  FROM new_size_variants nsv
  JOIN product_variant pv2 ON pv2.sku = nsv.new_sku
  JOIN media_assignment pm ON pm.variant_id = nsv.existing_variant_id
 WHERE NOT EXISTS (SELECT 1 FROM media_assignment x
                    WHERE x.variant_id = pv2.id AND x.media_id = pm.media_id);
