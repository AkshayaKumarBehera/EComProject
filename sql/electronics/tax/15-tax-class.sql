-- Electronics: GST class (18%), before products reference it
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ------------------------------------------------------------- 3. tax class
-- Consumer electronics sit at 18% GST in India, where every existing class on
-- this platform is an apparel rate. A product with no tax class is taxed at
-- zero, which would quietly understate every order.
INSERT INTO tax_class (code, name, hsn_code)
SELECT 'gst-electronics', 'Consumer electronics', '8518'
 WHERE NOT EXISTS (SELECT 1 FROM tax_class WHERE code = 'gst-electronics');

INSERT INTO tax_rate (tax_class_id, country, rate, valid_from)
-- 0.18, not 18.00: rates are fractions. 18.00 was read as 1800% by the
-- calculator, and V66 now rejects anything at or above 1.
SELECT tc.id, 'IN', 0.18, now() - interval '1 day'
  FROM tax_class tc
 WHERE tc.code = 'gst-electronics'
   AND NOT EXISTS (SELECT 1 FROM tax_rate tr
                    WHERE tr.tax_class_id = tc.id AND tr.country = 'IN');


COMMIT;
