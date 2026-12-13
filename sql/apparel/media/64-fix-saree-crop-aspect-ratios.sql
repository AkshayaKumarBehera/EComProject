-- ============================================================================
-- Fixes the four sarees whose gallery images (from a prior seed) were cropped
-- so narrow (down to 231px wide at 1200px tall) that object-fit: cover on the
-- product page's 3:4 frame zoomed them into an unrecognisable sliver — the
-- reported "clicking a thumbnail doesn't change the main image" bug was
-- actually every image looking like the same abstract close-up of fabric.
--
-- The underlying JPEG files were regenerated (same filenames) as a bust-to-hip
-- crop instead of full-length, which keeps the already-maximised width but
-- shortens the height — this file only corrects the width/height metadata
-- Postgres holds for them, since the bytes on disk changed size.
-- ============================================================================

WITH fixed(storage_key, w, h) AS (VALUES
    ('catalog/saree-floral-142-orange-grid.jpg', 385, 600),
    ('catalog/saree-floral-142-orange-zoom.jpg', 771, 1200),
    ('catalog/saree-floral-142-orange-2-grid.jpg', 445, 600),
    ('catalog/saree-floral-142-orange-2-zoom.jpg', 889, 1200),
    ('catalog/saree-floral-142-orange-3-grid.jpg', 427, 600),
    ('catalog/saree-floral-142-orange-3-zoom.jpg', 853, 1200),
    ('catalog/saree-floral-142-orange-5-grid.jpg', 444, 600),
    ('catalog/saree-floral-142-orange-5-zoom.jpg', 889, 1200),

    ('catalog/saree-mint-148-mint-grid.jpg', 484, 600),
    ('catalog/saree-mint-148-mint-zoom.jpg', 968, 1200),
    ('catalog/saree-mint-148-mint-2-grid.jpg', 381, 600),
    ('catalog/saree-mint-148-mint-2-zoom.jpg', 762, 1200),
    ('catalog/saree-mint-148-mint-3-grid.jpg', 391, 600),
    ('catalog/saree-mint-148-mint-3-zoom.jpg', 782, 1200),
    ('catalog/saree-mint-148-mint-4-grid.jpg', 427, 600),
    ('catalog/saree-mint-148-mint-4-zoom.jpg', 853, 1200),

    ('catalog/saree-maroon-156-maroon-grid.jpg', 289, 600),
    ('catalog/saree-maroon-156-maroon-zoom.jpg', 579, 1200),
    ('catalog/saree-maroon-156-maroon-2-grid.jpg', 519, 600),
    ('catalog/saree-maroon-156-maroon-2-zoom.jpg', 1038, 1200),

    ('catalog/saree-purple-163-purple-grid.jpg', 323, 600),
    ('catalog/saree-purple-163-purple-zoom.jpg', 646, 1200),
    ('catalog/saree-purple-163-purple-2-grid.jpg', 378, 600),
    ('catalog/saree-purple-163-purple-2-zoom.jpg', 757, 1200),
    ('catalog/saree-purple-163-purple-3-grid.jpg', 489, 600),
    ('catalog/saree-purple-163-purple-3-zoom.jpg', 978, 1200)
)
UPDATE media_asset m SET width = fixed.w, height = fixed.h
  FROM fixed WHERE m.storage_key = fixed.storage_key;

WITH fixed(storage_key, w, h) AS (VALUES
    ('catalog/saree-floral-142-orange-grid.jpg', 385, 600),
    ('catalog/saree-floral-142-orange-zoom.jpg', 771, 1200),
    ('catalog/saree-floral-142-orange-2-grid.jpg', 445, 600),
    ('catalog/saree-floral-142-orange-2-zoom.jpg', 889, 1200),
    ('catalog/saree-floral-142-orange-3-grid.jpg', 427, 600),
    ('catalog/saree-floral-142-orange-3-zoom.jpg', 853, 1200),
    ('catalog/saree-floral-142-orange-5-grid.jpg', 444, 600),
    ('catalog/saree-floral-142-orange-5-zoom.jpg', 889, 1200),

    ('catalog/saree-mint-148-mint-grid.jpg', 484, 600),
    ('catalog/saree-mint-148-mint-zoom.jpg', 968, 1200),
    ('catalog/saree-mint-148-mint-2-grid.jpg', 381, 600),
    ('catalog/saree-mint-148-mint-2-zoom.jpg', 762, 1200),
    ('catalog/saree-mint-148-mint-3-grid.jpg', 391, 600),
    ('catalog/saree-mint-148-mint-3-zoom.jpg', 782, 1200),
    ('catalog/saree-mint-148-mint-4-grid.jpg', 427, 600),
    ('catalog/saree-mint-148-mint-4-zoom.jpg', 853, 1200),

    ('catalog/saree-maroon-156-maroon-grid.jpg', 289, 600),
    ('catalog/saree-maroon-156-maroon-zoom.jpg', 579, 1200),
    ('catalog/saree-maroon-156-maroon-2-grid.jpg', 519, 600),
    ('catalog/saree-maroon-156-maroon-2-zoom.jpg', 1038, 1200),

    ('catalog/saree-purple-163-purple-grid.jpg', 323, 600),
    ('catalog/saree-purple-163-purple-zoom.jpg', 646, 1200),
    ('catalog/saree-purple-163-purple-2-grid.jpg', 378, 600),
    ('catalog/saree-purple-163-purple-2-zoom.jpg', 757, 1200),
    ('catalog/saree-purple-163-purple-3-grid.jpg', 489, 600),
    ('catalog/saree-purple-163-purple-3-zoom.jpg', 978, 1200)
)
UPDATE media_variant mr SET width = fixed.w, height = fixed.h
  FROM fixed WHERE mr.storage_key = fixed.storage_key;
