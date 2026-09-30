-- Apparel: GST rates, and the class every product takes
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.

BEGIN;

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

COMMIT;
