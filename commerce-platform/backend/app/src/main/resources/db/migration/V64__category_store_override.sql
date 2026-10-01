-- Editorial control over which departments a storefront's menu carries.
--
-- Navigation is derived: a category belongs to a store's menu unless something
-- in it sells elsewhere and nothing in it sells here. That answers the common
-- case well — publishing a product is the same act as putting its department in
-- the menu, with no second switch to forget — and it correctly keeps "Electronics"
-- out of an apparel header.
--
-- What it cannot do is tell two empty departments apart. "New in", "Kids",
-- "Home & lifestyle" and "Sale" all have no products anywhere, so no rule
-- reading the catalogue can know that an electronics site wants the last two
-- and not the first two. That is an editorial decision, and editorial decisions
-- need somewhere to be recorded.
--
-- An override, not a replacement. A row here settles one category for one
-- store; everything without a row keeps deriving. The alternative — an
-- inclusion list — would mean assigning every department in every store before
-- any menu worked at all, and would lose the property that publishing a product
-- is enough.
CREATE TABLE category_store (
    category_id UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    store_id    UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    -- false hides it here however well stocked it is; true shows it here even
    -- when everything in it sells somewhere else.
    visible     BOOLEAN NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by  VARCHAR(120),
    PRIMARY KEY (category_id, store_id)
);

CREATE INDEX idx_category_store_lookup ON category_store (store_id, category_id);

COMMENT ON TABLE category_store IS
    'Per-store navigation override. Absent means derive from what the store sells; '
    'present settles that category for that store either way.';

INSERT INTO permission (code, description) VALUES
    ('CATEGORY_NAVIGATION_MANAGE', 'Choose which departments a storefront menu carries')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code)
SELECT role_code, 'CATEGORY_NAVIGATION_MANAGE'
  FROM (VALUES ('ADMIN'), ('SUPER_ADMIN'), ('MERCHANDISER'), ('CATALOG_MANAGER')) roles(role_code)
ON CONFLICT DO NOTHING;
