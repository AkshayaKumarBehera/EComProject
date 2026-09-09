-- Departments are the one level of the taxonomy with nothing to order them by.
-- Every other category hangs off a category_parent edge that carries a
-- position; a root has no edge, so the navigation query's `ORDER BY position,
-- name` fell through to the name and the menu came out alphabetical — Home &
-- Lifestyle first, Women last. No shop arranges its departments alphabetically,
-- and the storefront's own fallback menu did not either, so the menu visibly
-- rearranged itself the moment the real taxonomy loaded.
--
-- Ordering *within* a parent deliberately stays on the edge. This is a DAG: a
-- category with two parents can sit third under one and first under the other,
-- and a single column on the category could only ever express one of those.
-- This column orders roots, where by definition there is no edge to carry it.

ALTER TABLE category
    ADD COLUMN position INT NOT NULL DEFAULT 0;

COMMENT ON COLUMN category.position IS
    'Order among root categories (departments). Ordering within a parent is per-edge '
    'and lives on category_parent.position, because a category may sit at different '
    'positions under different parents.';

-- Existing departments, in the order they are merchandised rather than the
-- order they were inserted. Anything not listed keeps position 0 and continues
-- to sort by name, which is the behaviour it has today.
-- New Arrivals leads: it is the department that changes most often, and the
-- reason a returning customer opens the site at all.
UPDATE category SET position =  10 WHERE code = 'new-in';
UPDATE category SET position =  20 WHERE code = 'women';
UPDATE category SET position =  30 WHERE code = 'men';
UPDATE category SET position =  40 WHERE code = 'kids';
UPDATE category SET position =  50 WHERE code = 'home-lifestyle';
UPDATE category SET position =  60 WHERE code = 'sale';
