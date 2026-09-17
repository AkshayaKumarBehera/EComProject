-- V37 — Let a Website inherit its defaults instead of always restating them.
--
-- The inheritance chain is Platform → Store → Website → WebsiteMarket, and
-- absence means inherit. `website.default_currency` and `default_locale` were
-- NOT NULL, so a website could never be absent: every website restated a value,
-- and the STORE level of the chain was unreachable for those two properties.
--
-- That is not a cosmetic gap. Restating is how a child silently stops tracking
-- its parent — change the store's default currency and every website keeps the
-- value it was created with, which is precisely the behaviour the hierarchy
-- exists to avoid.
--
-- Existing rows keep their values; nothing is nulled. A website only starts
-- inheriting when an operator clears the field deliberately.
ALTER TABLE website
    ALTER COLUMN default_currency DROP NOT NULL,
    ALTER COLUMN default_locale   DROP NOT NULL;

COMMENT ON COLUMN website.default_currency IS
    'NULL means inherit from the store. Resolved by EffectiveCommerceConfigurationResolver.';
COMMENT ON COLUMN website.default_locale IS
    'NULL means inherit from the store. Resolved by EffectiveCommerceConfigurationResolver.';
