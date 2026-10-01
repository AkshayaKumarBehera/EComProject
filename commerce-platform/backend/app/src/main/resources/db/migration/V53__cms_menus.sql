-- Menus, over the navigation tree that has existed since V1 and been read by
-- nothing.
--
-- navigation_node already models what a menu item is — a hierarchy of links to a
-- category, a CMS page or an external URL, with translated titles. What it has
-- no way to say is *which menu* an item belongs to, so a header and a footer
-- could not coexist: every root node under a store was one undifferentiated
-- tree.
--
-- The storefront's navigation today comes from the category tree instead, which
-- is why none of this was missed. That also means a merchandiser cannot put a
-- CMS page or a campaign link in the main menu at all.

CREATE TABLE cms_menu (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id          UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,

    -- Scoped like cms_page, and for the same reason: a footer that is right for
    -- India is not automatically right for the Gulf. Null means "every site of
    -- the store", so the common case is still one menu.
    website_id        UUID REFERENCES website(id) ON DELETE CASCADE,
    website_market_id UUID REFERENCES website_market(id) ON DELETE CASCADE,

    code              VARCHAR(80) NOT NULL,
    name              VARCHAR(160) NOT NULL,

    -- Where the storefront renders it. A menu without this is a list of links
    -- with nowhere to go.
    location          VARCHAR(20) NOT NULL DEFAULT 'HEADER'
        CHECK (location IN ('HEADER','FOOTER','MEGA','SIDEBAR')),

    status            VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED')),

    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version       BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT cms_menu_scope_consistent
        CHECK (website_market_id IS NULL OR website_id IS NOT NULL)
);

-- One menu per code within a scope, the same shape as cms_page's identity key.
CREATE UNIQUE INDEX uq_cms_menu_identity
    ON cms_menu (store_id, website_id, website_market_id, code) NULLS NOT DISTINCT;

ALTER TABLE navigation_node
    ADD COLUMN menu_id UUID REFERENCES cms_menu(id) ON DELETE CASCADE,
    -- From the ERD's CMS_MENU_ITEM. A link that opens a new tab and one that
    -- does not are different links to a shopper, and an item that is switched
    -- off should stay in the tree rather than be deleted and re-created.
    ADD COLUMN open_in_new_tab BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN icon VARCHAR(80),
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

-- Every item belongs to a menu, children included — the ERD's CMS_MENU_ITEM
-- carries menu_id on every row. Nesting is parent_id *within* that menu, so
-- "all items of this menu" is one predicate rather than a tree walk.
--
-- Left nullable only because navigation_node predates menus; a row without one
-- is unreachable and is treated as absent by the reader.
CREATE INDEX idx_navigation_node_roots ON navigation_node (menu_id, position)
    WHERE menu_id IS NOT NULL AND parent_id IS NULL;

CREATE INDEX idx_navigation_node_parent ON navigation_node (parent_id, position)
    WHERE parent_id IS NOT NULL;

INSERT INTO permission (code, description) VALUES
    ('CMS_MENU_MANAGE', 'Create and edit storefront menus')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'CMS_MENU_MANAGE'),
    ('SUPER_ADMIN', 'CMS_MENU_MANAGE'),
    ('CONTENT_MANAGER', 'CMS_MENU_MANAGE'),
    ('MERCHANDISER', 'CMS_MENU_MANAGE')
ON CONFLICT DO NOTHING;
