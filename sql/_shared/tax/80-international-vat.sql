-- Platform: VAT / GST for the countries outside India the stores sell to
--
-- Platform-wide rates (store_id NULL), so every store inherits them; a store
-- that needs a different rate adds its own in the Backoffice under
-- Base Store → Tax, which replaces these for that store and country.
-- See sql/README.md for run order. Idempotent: guarded per class and country.
--
-- Runs last, because it gives a rate to every tax class that exists, and the
-- electronics class is created by electronics/tax/15-tax-class.sql.
--
-- Until this existed every non-India order was taxed at 0%.
--
-- Each country's standard rate, applied to every class. India's GST classes
-- distinguish apparel from electronics; these countries tax both at the
-- standard rate for adult goods. Reduced rates (UK children's clothing at 0%,
-- for instance) need classes of their own and are not modelled here.
--
-- Deliberately absent:
--   US — sales tax is levied by state (and county), 0% to over 10%. One
--        national number would be wrong almost everywhere.
--   CA — GST 5% plus a provincial tax that takes the total to 5–15%. Same
--        problem.
-- Both take a rate per state or province instead: Backoffice → Base Store →
-- Tax, choose the country, then the state in "Applies in" (the list is
-- country_region, V67). Enter them once tax advice says which states and
-- provinces the business is registered in; until then those orders are
-- taxed at 0%, and the Tax tab says so.
-- gst-exempt stays exempt everywhere.

BEGIN;

INSERT INTO tax_rate (tax_class_id, country, rate, min_item_value, valid_from)
SELECT tc.id, v.country, v.rate, 0, now() - interval '1 day'
  FROM tax_class tc
 CROSS JOIN (VALUES ('GB', 0.20),    -- UK VAT standard rate
                    ('DE', 0.19),    -- Mehrwertsteuer, Regelsatz
                    ('FR', 0.20),    -- TVA, taux normal
                    ('AU', 0.10),    -- GST
                    ('SG', 0.09),    -- GST (from 1 Jan 2024)
                    ('AE', 0.05))    -- VAT
       AS v(country, rate)
 WHERE tc.code <> 'gst-exempt'
   AND NOT EXISTS (SELECT 1 FROM tax_rate r
                    WHERE r.tax_class_id = tc.id
                      AND r.country = v.country
                      AND r.store_id IS NULL);

COMMIT;
