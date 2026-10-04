-- Electronics: cash on delivery, and its cap
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- Capped, as apparel is at ₹5,000, because return-to-origin losses on a
-- high-value COD parcel exceed the margin on it — and electronics parcels are
-- the high-value ones: the ₹12,999 headphones were being sent cash on delivery
-- with no limit at all. ₹10,000 is a development placeholder; the real figure
-- is a finance decision, and is set in the Backoffice on the store's checkout
-- settings. COD stays free of surcharge here.
UPDATE store SET cod_enabled = true, cod_max_order_value = 10000
 WHERE code = 'IN-ELEC';

COMMIT;
