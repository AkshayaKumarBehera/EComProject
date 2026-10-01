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

COMMIT;
