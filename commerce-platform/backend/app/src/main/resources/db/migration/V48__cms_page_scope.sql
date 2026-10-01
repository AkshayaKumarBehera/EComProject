-- Website and Market targeting for locally authored pages.
--
-- cms_page keyed on store_id alone, so every market on a store saw the same
-- page: the Gulf home page was the Indian one, and §22's market-specific content
-- was unreachable through the built-in CMS however it was configured.
--
-- Nullable rather than a second table, because the common case is one page for
-- everybody. A global page stays a single row; a market that needs its own gets
-- a second row that outranks it, instead of every page being duplicated across
-- every market to express a difference that usually does not exist.
--
--   WebsiteMarket + locale   most specific
--   Website + locale
--   Store + locale           the global page
ALTER TABLE cms_page
    ADD COLUMN website_id        UUID REFERENCES website(id) ON DELETE CASCADE,
    ADD COLUMN website_market_id UUID REFERENCES website_market(id) ON DELETE CASCADE;

-- A market-scoped row implies the website it belongs to; recording only the
-- market would make "which website is this for" a join away on the hot read
-- path, and allow a pair that disagree.
ALTER TABLE cms_page
    ADD CONSTRAINT cms_page_scope_consistent
    CHECK (website_market_id IS NULL OR website_id IS NOT NULL);

-- The existing unique key was (store_id, code) — one page per code per store,
-- which is exactly what now has to give. Codes repeat across scopes; what must
-- stay unique is a code within one scope.
DROP INDEX IF EXISTS uq_cms_page_store_code;
ALTER TABLE cms_page DROP CONSTRAINT IF EXISTS cms_page_store_id_code_key;

-- Three partial indexes rather than one over nullable columns: in Postgres NULLs
-- do not compare equal, so a plain unique index would happily admit two global
-- pages with the same code.
CREATE UNIQUE INDEX uq_cms_page_store_scope ON cms_page (store_id, code)
    WHERE website_id IS NULL AND website_market_id IS NULL;
CREATE UNIQUE INDEX uq_cms_page_website_scope ON cms_page (website_id, code)
    WHERE website_id IS NOT NULL AND website_market_id IS NULL;
CREATE UNIQUE INDEX uq_cms_page_market_scope ON cms_page (website_market_id, code)
    WHERE website_market_id IS NOT NULL;

-- The delivery lookup walks the three scopes for one code; this covers all three.
DROP INDEX IF EXISTS idx_cms_page_delivery;
CREATE INDEX idx_cms_page_delivery
    ON cms_page (store_id, code, status, website_market_id, website_id);
