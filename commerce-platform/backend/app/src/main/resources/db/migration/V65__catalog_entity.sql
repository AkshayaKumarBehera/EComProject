-- The catalog, as a thing rather than an implication.
--
-- Until now a "catalog" was whatever a store happened to have published:
-- `product_store` said which products were live where, and every store shared
-- one category tree. That works for one shop and stops working the moment there
-- are two — the Backoffice's own Catalog tab had nothing structural to show, so
-- it listed every product on the platform with a yes/no beside it, apparel
-- kurtas included, on an electronics store.
--
-- Structure now: store -> catalog -> category -> product -> variant.
--
-- A category belongs to exactly one catalog. That is the constraint that makes
-- the hierarchy mean something: "which catalog is this category in" has one
-- answer, so a drill-down terminates and a product's place in the tree is not a
-- matter of which path you took to reach it.
--
-- A store carries several. That is how the shared departments survive without
-- being duplicated: "Home & lifestyle" and "Sale" sit in their own catalog that
-- both storefronts carry, rather than existing twice and having to be edited
-- twice. It is also the ordinary arrangement anywhere this model is used — a
-- store carries a product catalog and a content catalog, not one of each thing.
--
-- What this does NOT change: `product_store` still decides what is live where,
-- and `category_store` (V64) still decides which departments a storefront's menu
-- carries. Catalog is structure; those two are visibility. A category can be in
-- a store's catalog and still be hidden from its menu, which is exactly what
-- "Kids" is on the electronics site.

CREATE TABLE catalog (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,
    name        VARCHAR(160) NOT NULL,

    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),

    -- Where a category goes when nothing says otherwise. A category cannot exist
    -- outside a catalog, so something has to answer that, and the alternative —
    -- demanding a catalog at every call site that creates one — makes the common
    -- single-catalog case pay for the rare multi-catalog one.
    is_default  BOOLEAN NOT NULL DEFAULT false,

    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

-- At most one, enforced rather than agreed: two defaults and "the" default
-- becomes whichever row the query happened to return first.
CREATE UNIQUE INDEX uq_catalog_single_default ON catalog (is_default) WHERE is_default;

COMMENT ON TABLE catalog IS
    'A named body of merchandise. Categories belong to exactly one; stores carry several.';

-- Ordered, because a store's catalogs are shown in a list and "first" is a
-- merchandising decision rather than whatever the join happened to return.
CREATE TABLE store_catalog (
    store_id   UUID NOT NULL REFERENCES store(id)   ON DELETE CASCADE,
    catalog_id UUID NOT NULL REFERENCES catalog(id) ON DELETE CASCADE,
    position   INT  NOT NULL DEFAULT 0,
    PRIMARY KEY (store_id, catalog_id)
);

CREATE INDEX idx_store_catalog_by_catalog ON store_catalog (catalog_id);

-- Nullable for the backfill below, then made NOT NULL once every row is placed.
ALTER TABLE category ADD COLUMN catalog_id UUID REFERENCES catalog(id);

-- Apparel is the default because it is what this platform was before there was
-- a second storefront: a category created with no catalog named belongs where
-- every category already belonged.
INSERT INTO catalog (code, name, is_default) VALUES
    ('apparel',     'Apparel',            true),
    ('electronics', 'Electronics',        false),
    ('shared',      'Shared departments', false)
ON CONFLICT (code) DO NOTHING;

-- Assign by subtree. The taxonomy is a DAG — `festive` and `handloom` each sit
-- under both Men and Women — so a category can be reached by more than one
-- path, and the assignment has to be by root rather than by parent.
--
-- Electronics and Shared are claimed first and Apparel takes the remainder,
-- which makes the result independent of row order. The guard afterwards is what
-- makes that safe rather than merely hoped for: if the two named subtrees ever
-- overlap, this fails here instead of silently resolving to whichever ran last.
WITH RECURSIVE named(root, id) AS (
    SELECT c.code, c.id FROM category c
     WHERE c.code IN ('electronics', 'home-lifestyle', 'sale')
    UNION
    SELECT n.root, child.id
      FROM named n
      JOIN category_parent cp ON cp.parent_id = n.id
      JOIN category child     ON child.id = cp.category_id
),
resolved AS (
    SELECT id,
           CASE WHEN root = 'electronics' THEN 'electronics' ELSE 'shared' END AS catalog_code
      FROM named
),
checked AS (
    SELECT id, min(catalog_code) AS catalog_code, count(DISTINCT catalog_code) AS claims
      FROM resolved GROUP BY id
)
UPDATE category c
   SET catalog_id = cat.id
  FROM checked ch
  JOIN catalog cat ON cat.code = ch.catalog_code
 WHERE c.id = ch.id
   AND ch.claims = 1;

DO $$
DECLARE contested INT;
BEGIN
    -- Anything left unplaced that sits under one of the named roots means a
    -- category was claimed by two catalogs at once, which the model forbids.
    WITH RECURSIVE named(root, id) AS (
        SELECT c.code, c.id FROM category c
         WHERE c.code IN ('electronics', 'home-lifestyle', 'sale')
        UNION
        SELECT n.root, child.id
          FROM named n
          JOIN category_parent cp ON cp.parent_id = n.id
          JOIN category child     ON child.id = cp.category_id
    )
    SELECT count(*) INTO contested
      FROM (SELECT id FROM named GROUP BY id
             HAVING count(DISTINCT CASE WHEN root = 'electronics' THEN 'electronics'
                                        ELSE 'shared' END) > 1) x;
    IF contested > 0 THEN
        RAISE EXCEPTION
            '% categories sit under both the electronics and the shared roots. A '
            'category belongs to exactly one catalog, so this has to be resolved '
            'in the taxonomy before it can be split.', contested;
    END IF;
END $$;

-- Everything the named subtrees did not claim is apparel, which is what this
-- platform was before there was a second storefront.
UPDATE category
   SET catalog_id = (SELECT id FROM catalog WHERE code = 'apparel')
 WHERE catalog_id IS NULL;

-- A category with no catalog named goes in the default one.
--
-- The same rule CategoryService already applies, moved to where every writer
-- meets it: JPA, the seed files, a fixture inserting a row directly. Without
-- this, making the column NOT NULL breaks every `INSERT INTO category (code)`
-- ever written, and the rule would have to be remembered independently at each
-- of them.
--
-- It fills a gap, never overrides: a row that names its catalog keeps it, which
-- is how the electronics seed puts its categories somewhere other than the
-- default.
CREATE OR REPLACE FUNCTION assign_default_catalog() RETURNS trigger AS $$
BEGIN
    IF NEW.catalog_id IS NULL THEN
        SELECT id INTO NEW.catalog_id FROM catalog WHERE is_default;
        IF NEW.catalog_id IS NULL THEN
            RAISE EXCEPTION
                'Category % names no catalog and no default catalog is set, so there '
                'is nowhere to put it.', NEW.code;
        END IF;
    END IF;
    RETURN NEW;
END $$ LANGUAGE plpgsql;

CREATE TRIGGER category_default_catalog
    BEFORE INSERT ON category
    FOR EACH ROW EXECUTE FUNCTION assign_default_catalog();

ALTER TABLE category ALTER COLUMN catalog_id SET NOT NULL;

CREATE INDEX idx_category_catalog ON category (catalog_id);

-- Each storefront carries its own merchandise plus the departments both share.
INSERT INTO store_catalog (store_id, catalog_id, position)
SELECT s.id, c.id, v.position
  FROM (VALUES ('IN-WEB',  'apparel',     0),
               ('IN-WEB',  'shared',      1),
               ('IN-ELEC', 'electronics', 0),
               ('IN-ELEC', 'shared',      1)) AS v(store_code, catalog_code, position)
  JOIN store s   ON s.code = v.store_code
  JOIN catalog c ON c.code = v.catalog_code
ON CONFLICT (store_id, catalog_id) DO NOTHING;
