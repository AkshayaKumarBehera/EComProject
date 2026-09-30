-- Apparel: cash on delivery, and its cap
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- ---------------------------------------------------------------- COD
-- Capped because return-to-origin losses on a high-value COD parcel exceed the
-- margin on it.
UPDATE store SET cod_enabled = true, cod_surcharge = 49, cod_max_order_value = 5000
 WHERE code = 'IN-WEB';

COMMIT;
