-- Which visual identity a website renders.
--
-- V33 put theme_code on the store, which was the right level when a store had
-- one storefront. It no longer does: a store can carry several websites, and
-- the whole reason to run more than one is usually that they should not look
-- alike — a trade site and a consumer site off the same catalogue being the
-- obvious pair.
--
-- Nullable, and null means inherit. The store's theme stays the answer for
-- every website that has not been given one of its own, so this migration
-- changes nothing about what any existing site renders. A NOT NULL DEFAULT
-- would have copied the store's theme onto every website as a value, and the
-- copies would then stop following the store when somebody rethemed it.
ALTER TABLE website
    ADD COLUMN theme_code VARCHAR(40);

COMMENT ON COLUMN website.theme_code IS
    'Storefront theme token set for this website; NULL inherits store.theme_code. '
    'Must match a theme/<code>/tokens.scss in the storefront bundle.';
