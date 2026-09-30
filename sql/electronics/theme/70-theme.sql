-- Electronics: the store's visual identity
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.
--
-- Two brands on one platform, so the theme is data rather than a build flag.
-- `store.theme_code` is the floor every site of this store falls back to.
--
-- The website deliberately leaves `website.theme_code` NULL, which means
-- "inherit the store's" — see store/12-website.sql. A site only carries its own
-- theme when it genuinely differs from its store's, so the common case stays
-- one row rather than one per site.
--
-- Runs after store/10-store.sql, which creates the row this updates.

BEGIN;

UPDATE store
   SET theme_code = 'electronics'
 WHERE code = 'IN-ELEC';

COMMIT;
