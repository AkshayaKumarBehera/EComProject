-- Electronics: the store record
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ---------------------------------------------------------------- 1. store
-- IN-ELEC already exists as a DRAFT with no URL. Finishing it rather than
-- creating a second one: a duplicate would leave the original draft lying
-- around looking like the real thing.
--
-- Both `status` and `active` are set. They are separate columns and they are
-- not redundant: `status` is the lifecycle an operator sees, `active` is the
-- boolean StoreDirectory actually filters on. Setting only the first leaves a
-- store that reads ACTIVE in the Backoffice and resolves to nothing at all,
-- which is precisely what happened the first time this seed ran.
--
-- The store's visual identity is set separately, in theme/70-theme.sql.
UPDATE store
   SET url_path = 'electronics',
       name = 'Kalā Electronics',
       status = 'ACTIVE',
       active = true
 WHERE code = 'IN-ELEC';

COMMIT;
