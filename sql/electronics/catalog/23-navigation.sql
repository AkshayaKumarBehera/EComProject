-- Electronics: which departments its menu carries
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ------------------------------------------------- 10b. menu for this store
-- Navigation derives itself from what a store sells, which gets the stocked
-- departments right: "Electronics" appears here and not in apparel, and the
-- apparel departments appear there and not here.
--
-- What it cannot decide is the empty ones. "New in", "Kids", "Home & lifestyle"
-- and "Sale" have no products anywhere, so nothing in the catalogue
-- distinguishes them, and all four appear in every menu. An electronics site
-- carrying "Kids" is an editorial mistake rather than a data one — so the
-- decision is recorded rather than inferred.
--
-- Home & lifestyle and Sale are deliberately left deriving: both make sense on
-- an electronics site, and a row saying "show" would pin them even if the rule
-- later decided otherwise.
INSERT INTO category_store (category_id, store_id, visible, updated_by)
SELECT c.id, s.id, false, 'dev-seed'
  FROM category c, store s
 WHERE s.code = 'IN-ELEC' AND c.code IN ('new-in', 'kids')
ON CONFLICT (category_id, store_id) DO NOTHING;


COMMIT;
