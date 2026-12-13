-- Electronics: the store record
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ---------------------------------------------------------------- 1. store
-- IN-ELEC is created here if it does not exist yet, so a fresh database gets
-- the store too; every other electronics file finds it by code. Where it was
-- already created by hand in the Backoffice (as a DRAFT with no URL), the insert
-- does nothing and the update below finishes that row rather than adding a
-- second one that would look like the real thing.
--
-- Both `status` and `active` are set. They are separate columns and they are
-- not redundant: `status` is the lifecycle an operator sees, `active` is the
-- boolean StoreDirectory actually filters on. Setting only the first leaves a
-- store that reads ACTIVE in the Backoffice and resolves to nothing at all,
-- which is precisely what happened the first time this seed ran.
--
-- The store's visual identity is set separately, in theme/70-theme.sql.
INSERT INTO store (code, name, default_locale, default_currency)
VALUES ('IN-ELEC', 'Kalā Electronics', 'en-IN', 'INR')
ON CONFLICT (code) DO NOTHING;

INSERT INTO store_locale (store_id, locale)
SELECT id, 'en-IN' FROM store WHERE code = 'IN-ELEC' ON CONFLICT DO NOTHING;
INSERT INTO store_currency (store_id, currency)
SELECT id, 'INR' FROM store WHERE code = 'IN-ELEC' ON CONFLICT DO NOTHING;

UPDATE store
   SET url_path = 'electronics',
       name = 'Kalā Electronics',
       status = 'ACTIVE',
       active = true
 WHERE code = 'IN-ELEC';

COMMIT;
