-- Apparel: the store, its locale and its currency
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

INSERT INTO locale (code, name) VALUES ('en-IN', 'English (India)') ON CONFLICT DO NOTHING;
INSERT INTO currency (code) VALUES ('INR') ON CONFLICT DO NOTHING;

INSERT INTO store (code, name, default_locale, default_currency)
VALUES ('IN-WEB', 'Kalā India', 'en-IN', 'INR')
ON CONFLICT (code) DO NOTHING;

INSERT INTO store_locale (store_id, locale)
SELECT id, 'en-IN' FROM store WHERE code = 'IN-WEB' ON CONFLICT DO NOTHING;
INSERT INTO store_currency (store_id, currency)
SELECT id, 'INR' FROM store WHERE code = 'IN-WEB' ON CONFLICT DO NOTHING;

-- Reachable and live. Without these the store is a DRAFT with no URL: the
-- storefront lists only active stores that have a path, so every apparel link
-- fell through to the electronics store. `apparel` is the segment the
-- storefront's canonical URLs use (/in/apparel/c/sarees). `status` is what an
-- operator sees, `active` what StoreDirectory filters on; both are set.
UPDATE store
   SET url_path = 'apparel',
       status = 'ACTIVE',
       active = true
 WHERE code = 'IN-WEB';

-- The flagship answers a bare "/". Only when no store is the default yet, so a
-- choice an operator already made in the Backoffice is left alone.
UPDATE store SET is_default = true
 WHERE code = 'IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM store WHERE is_default);

COMMIT;
