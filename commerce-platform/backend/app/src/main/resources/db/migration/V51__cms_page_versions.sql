-- Split cms_page into a stable page identity and its versions.
--
-- V50 modelled a version as another cms_page row, linked by supersedes_page_id.
-- That worked, and it cost the page its identity: promoting a staged version
-- makes the staged row the live one, so the page's id changes every time
-- something is approved. Nothing references cms_page.id today, which is the only
-- reason it has not bitten — but CMS_MENU_ITEM.page_id and the existing
-- navigation_node.page_id both point at a page, and a menu item would dangle the
-- first time an editor approved a change.
--
--   cms_page           the page                     stable id, one per scope+code
--   cms_page_version   what it has looked like      DRAFT / PENDING_APPROVAL /
--                                                   PUBLISHED / ARCHIVED
--
-- Components and translations hang off the version, so a staged edit cannot
-- leak into what the storefront is serving.

CREATE TABLE cms_page_version (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    page_id            UUID NOT NULL REFERENCES cms_page(id) ON DELETE CASCADE,

    -- Ordinal within the page, for operators reading a history rather than for
    -- the resolver, which asks about status.
    version_number     INT NOT NULL,

    status             VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','PENDING_APPROVAL','PUBLISHED','ARCHIVED')),

    -- The ERD's effective_from/effective_to; valid_from/valid_to under the old
    -- names, moved off the page because a scheduled change is a property of the
    -- version being scheduled.
    effective_from     TIMESTAMPTZ,
    effective_to       TIMESTAMPTZ,

    -- Who did what. The staff_audit trail answers this too, but a version that
    -- carries its own author and approver can be shown in the editor without
    -- joining an audit log.
    created_by         UUID REFERENCES staff_user(id) ON DELETE SET NULL,
    published_by       UUID REFERENCES staff_user(id) ON DELETE SET NULL,
    published_at       TIMESTAMPTZ,

    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version        BIGINT NOT NULL DEFAULT 0
);

-- ------------------------------------------------------------------ migrate
-- Rows sharing a scope and code are versions of one page. Whichever is live
-- survives as the page; the rest become its history.
ALTER TABLE cms_page ADD COLUMN identity_id UUID;

UPDATE cms_page p SET identity_id = s.survivor
  FROM (
    SELECT store_id, website_id, website_market_id, code,
           (array_agg(id ORDER BY (status = 'PUBLISHED') DESC, created_at))[1] AS survivor
      FROM cms_page
     GROUP BY store_id, website_id, website_market_id, code
  ) s
 WHERE p.store_id = s.store_id
   AND p.website_id IS NOT DISTINCT FROM s.website_id
   AND p.website_market_id IS NOT DISTINCT FROM s.website_market_id
   AND p.code = s.code;

-- The version keeps the old row's id. That is what lets cms_page_translation and
-- page_slot_component be repointed by renaming a column rather than rewriting
-- their rows — their page_id values are already the ids these versions now have.
INSERT INTO cms_page_version (id, page_id, version_number, status, effective_from, effective_to,
                              published_at, created_at, updated_at)
SELECT p.id, p.identity_id,
       row_number() OVER (PARTITION BY p.identity_id ORDER BY p.created_at, p.id),
       p.status, p.valid_from, p.valid_to, p.published_at, p.created_at, p.updated_at
  FROM cms_page p;


-- ------------------------------------------------------- repoint the children
ALTER TABLE cms_page_translation RENAME COLUMN page_id TO page_version_id;
ALTER TABLE cms_page_translation DROP CONSTRAINT IF EXISTS cms_page_translation_page_id_fkey;
ALTER TABLE cms_page_translation
    ADD CONSTRAINT cms_page_translation_version_fkey
    FOREIGN KEY (page_version_id) REFERENCES cms_page_version(id) ON DELETE CASCADE;

ALTER TABLE page_slot_component RENAME COLUMN page_id TO page_version_id;
ALTER TABLE page_slot_component DROP CONSTRAINT IF EXISTS page_slot_component_page_id_fkey;
ALTER TABLE page_slot_component
    ADD CONSTRAINT page_slot_component_version_fkey
    FOREIGN KEY (page_version_id) REFERENCES cms_page_version(id) ON DELETE CASCADE;

-- cms_restriction and navigation_node keep pointing at the page, which is the
-- whole point of this change: those are references to "the page", and they must
-- not move when a version is approved. Both are unused today.

-- Only now are the superseded rows removed. Deleting them while
-- cms_page_translation and page_slot_component still referenced cms_page would
-- cascade straight through and take every archived version's content with it —
-- which is exactly what happened the first time this migration was written, and
-- was only visible on a database that already had history in it.
DELETE FROM cms_page WHERE id <> identity_id;

-- ------------------------------------------------------------- tidy cms_page
ALTER TABLE cms_page
    DROP COLUMN identity_id,
    DROP COLUMN status,
    DROP COLUMN published_at,
    DROP COLUMN valid_from,
    DROP COLUMN valid_to,
    DROP COLUMN supersedes_page_id;

-- V50's two lanes were a workaround for versions living in this table. With them
-- gone, a page is simply unique within its scope.
DROP INDEX IF EXISTS uq_cms_page_online;
DROP INDEX IF EXISTS uq_cms_page_working;
CREATE UNIQUE INDEX uq_cms_page_identity
    ON cms_page (store_id, website_id, website_market_id, code) NULLS NOT DISTINCT;

-- The lane rule moves to the version: one online, one being worked on, any
-- number archived.
CREATE UNIQUE INDEX uq_cms_page_version_online
    ON cms_page_version (page_id) WHERE status = 'PUBLISHED';
CREATE UNIQUE INDEX uq_cms_page_version_working
    ON cms_page_version (page_id) WHERE status IN ('DRAFT','PENDING_APPROVAL');
CREATE UNIQUE INDEX uq_cms_page_version_number ON cms_page_version (page_id, version_number);

DROP INDEX IF EXISTS idx_cms_page_supersedes;
CREATE INDEX idx_cms_page_version_delivery ON cms_page_version (page_id, status);
