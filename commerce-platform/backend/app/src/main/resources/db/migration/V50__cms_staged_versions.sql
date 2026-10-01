-- A live page is never edited in place.
--
-- update() set status='DRAFT' on the row that was serving, so an editor fixing a
-- typo took the page off the storefront until somebody remembered to publish it
-- again. The live page must keep serving while the edit waits:
--
--   PUBLISHED          the version the storefront reads      (online)
--   PENDING_APPROVAL   the edit, waiting for a content manager (staged)
--   DRAFT              a page that has never been online
--   ARCHIVED           a version that has been superseded, or retired
--
-- Approval promotes the staged row and archives the one it replaced, so going
-- live is one transaction rather than a gap during which the page is missing.

-- Which online row a staged edit will replace. Null on a first-time draft, which
-- has nothing to supersede.
ALTER TABLE cms_page
    ADD COLUMN supersedes_page_id UUID REFERENCES cms_page(id) ON DELETE SET NULL;

-- V48's indexes keyed (scope, code) across every status, which allowed only one
-- row per code — exactly what staging needs two of. Uniqueness now applies
-- within a lane instead: one online version, one working version.
DROP INDEX IF EXISTS uq_cms_page_store_scope;
DROP INDEX IF EXISTS uq_cms_page_website_scope;
DROP INDEX IF EXISTS uq_cms_page_market_scope;

-- NULLS NOT DISTINCT (PostgreSQL 15+) is what lets one index cover all three
-- scopes. Without it two global pages — both with NULL website and market —
-- would not collide, because NULLs never compare equal, and the whole point of
-- the key would be lost on the commonest case.
CREATE UNIQUE INDEX uq_cms_page_online
    ON cms_page (store_id, website_id, website_market_id, code) NULLS NOT DISTINCT
    WHERE status = 'PUBLISHED';

CREATE UNIQUE INDEX uq_cms_page_working
    ON cms_page (store_id, website_id, website_market_id, code) NULLS NOT DISTINCT
    WHERE status IN ('DRAFT', 'PENDING_APPROVAL');

-- Archived rows are history and deliberately unconstrained: every superseded
-- version of a page keeps its row, and there may be many for one code.

CREATE INDEX idx_cms_page_supersedes ON cms_page (supersedes_page_id)
    WHERE supersedes_page_id IS NOT NULL;

-- Approving is a separate capability from authoring. Granted to the same roles
-- that can already manage content, so nothing changes for anyone today — it
-- exists so an author-only role can be created without also granting the right
-- to put their own work live.
INSERT INTO permission (code, description) VALUES
    ('CMS_CONTENT_APPROVE', 'Approve staged content and put it online')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'CMS_CONTENT_APPROVE'),
    ('SUPER_ADMIN', 'CMS_CONTENT_APPROVE'),
    ('CONTENT_MANAGER', 'CMS_CONTENT_APPROVE')
ON CONFLICT DO NOTHING;
