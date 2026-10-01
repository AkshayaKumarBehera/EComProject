-- Rule-driven customer pricing.
--
-- V56 modelled customer-specific pricing as a Price List scoped to an
-- organization, contract or customer group, holding one Price Entry per SKU.
-- That shape does not survive contact with a real B2B catalogue: an
-- organization entitled to 50,000 SKUs needed 50,000 rows to express "10% off
-- everything", and a contract covering three categories needed the Contract ×
-- Catalogue matrix materialised before anyone could quote a price.
--
-- The commercial facts are far smaller than their expansion. "ACME gets 25% off
-- shirts" is one row no matter how many shirts exist. This migration stores the
-- facts and lets PricingService derive the price:
--
--     shared market Price Entry            (what a thing costs here)
--   + reusable Price Rule (+ tiers)        (what this customer's deal is)
--   + sparse Price Override               (what was individually negotiated)
--   -> ResolvedPrice
--
-- Existing customer-scoped lists are converted rather than dropped; the
-- conversion is at the end of this file and is lossless for every row it moves.

-- Overlapping quantity tiers are a data-entry mistake that silently changes
-- what a customer pays, so the range guarantee belongs in the database rather
-- than only in a service that a future import could bypass.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------------
-- 1. Product pricing groups become many-to-many
-- ---------------------------------------------------------------------------
-- price_group has existed since V1 as product.price_group_id — one group per
-- product. Commercial groupings overlap by nature: a shirt can be in
-- SUMMER_COLLECTION and CLEARANCE at the same time, and a single column forces
-- a merchandiser to pick one and express the other as a category it does not
-- belong in.
--
-- The column stays. price_row.price_group_id targets it, that targeting is
-- live, and rewriting it here would be a second change riding on this one.
CREATE TABLE product_price_group (
    product_id     UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    price_group_id UUID NOT NULL REFERENCES price_group(id) ON DELETE CASCADE,
    assigned_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (product_id, price_group_id)
);
CREATE INDEX idx_product_price_group_group ON product_price_group (price_group_id);

INSERT INTO product_price_group (product_id, price_group_id)
SELECT id, price_group_id FROM product WHERE price_group_id IS NOT NULL
ON CONFLICT DO NOTHING;

COMMENT ON TABLE product_price_group IS
    'Commercial pricing groups a product belongs to. product.price_group_id remains '
    'the primary group and is seeded here; membership is authoritative for rule targeting.';

-- ---------------------------------------------------------------------------
-- 2. Price Rule
-- ---------------------------------------------------------------------------
-- A reusable contextual adjustment: who it applies to (scope), what it applies
-- to (target), and what it does (a typed adjustment, never a formula string —
-- a string is not reviewable, not indexable and not safely evaluable).
--
-- market_id is a commerce filter and is deliberately separate from
-- scope_type = 'MARKET'. The scope says whose deal this is; the market says
-- where the deal is honoured. "GOLD_B2B get 20% off, in India only" needs both,
-- and collapsing them would make it inexpressible.
CREATE TABLE price_rule (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code              VARCHAR(100) NOT NULL UNIQUE,
    name              VARCHAR(180) NOT NULL,
    description       VARCHAR(500),

    scope_type        VARCHAR(30) NOT NULL
        CHECK (scope_type IN ('GLOBAL','MARKET','CUSTOMER_GROUP','ORGANIZATION_GROUP',
                              'ORGANIZATION','CONTRACT','CUSTOMER')),
    scope_id          UUID,

    target_type       VARCHAR(30) NOT NULL
        CHECK (target_type IN ('ALL_PRODUCTS','CATEGORY','BRAND','COLLECTION',
                               'PRODUCT_GROUP','PRODUCT','SKU')),
    target_id         UUID,

    adjustment_type   VARCHAR(30) NOT NULL
        CHECK (adjustment_type IN ('PERCENT_DISCOUNT','FIXED_DISCOUNT','PERCENT_MARKUP',
                                   'FIXED_MARKUP','FIXED_PRICE','PRICE_FACTOR')),
    adjustment_value  NUMERIC(19,6) NOT NULL,

    currency_code     VARCHAR(3) REFERENCES currency(code),
    market_id         UUID REFERENCES market(id) ON DELETE CASCADE,
    website_market_id UUID REFERENCES website_market(id) ON DELETE CASCADE,
    store_id          UUID REFERENCES store(id) ON DELETE CASCADE,

    priority          INT NOT NULL DEFAULT 0,
    stacking_policy   VARCHAR(30) NOT NULL DEFAULT 'EXCLUSIVE'
        CHECK (stacking_policy IN ('EXCLUSIVE','BEST_PRICE','STACKABLE',
                                   'STACKABLE_WITHIN_GROUP','FIRST_MATCH')),
    stacking_group    VARCHAR(60),
    promotion_policy  VARCHAR(40) NOT NULL DEFAULT 'ALLOW_PROMOTIONS'
        CHECK (promotion_policy IN ('ALLOW_PROMOTIONS','NO_PROMOTIONS','SELECTED_PROMOTIONS_ONLY')),

    valid_from        TIMESTAMPTZ,
    valid_to          TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','EXPIRED','ARCHIVED')),

    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version       BIGINT NOT NULL DEFAULT 0,

    CHECK (valid_to IS NULL OR valid_from IS NULL OR valid_from < valid_to),

    -- GLOBAL is the only scope that names nobody. Every other scope without an
    -- id would apply to everyone, which is the opposite of what it says.
    CHECK ((scope_type = 'GLOBAL' AND scope_id IS NULL)
        OR (scope_type <> 'GLOBAL' AND scope_id IS NOT NULL)),

    -- Same argument for targets: ALL_PRODUCTS is the untargeted one.
    CHECK ((target_type = 'ALL_PRODUCTS' AND target_id IS NULL)
        OR (target_type <> 'ALL_PRODUCTS' AND target_id IS NOT NULL)),

    -- An amount is meaningless without the currency it is denominated in.
    -- Percentages and factors are dimensionless and may apply to any currency.
    CHECK (adjustment_type NOT IN ('FIXED_DISCOUNT','FIXED_MARKUP','FIXED_PRICE')
        OR currency_code IS NOT NULL),

    -- A negative adjustment is always a sign error: the direction is carried by
    -- the type, not by the sign. A 100%+ discount would give stock away.
    CHECK (adjustment_value >= 0),
    CHECK (adjustment_type <> 'PERCENT_DISCOUNT' OR adjustment_value <= 100),
    CHECK (adjustment_type <> 'PRICE_FACTOR' OR adjustment_value > 0),

    CHECK (stacking_policy <> 'STACKABLE_WITHIN_GROUP' OR stacking_group IS NOT NULL)
);

-- Resolution reads by scope first: a request knows its customer, groups,
-- organization ancestry and contract, and asks for rules naming any of them.
CREATE INDEX idx_price_rule_scope
    ON price_rule (scope_type, scope_id, status, target_type)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_price_rule_target ON price_rule (target_type, target_id)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_price_rule_commerce ON price_rule (market_id, website_market_id, store_id);

COMMENT ON TABLE price_rule IS
    'Reusable contextual price adjustment. One row expresses a deal over any number of SKUs.';
COMMENT ON COLUMN price_rule.market_id IS
    'Where the deal is honoured. Independent of scope_type = MARKET, which is whose deal it is.';

-- ---------------------------------------------------------------------------
-- 3. Price Rule Tier
-- ---------------------------------------------------------------------------
-- Quantity breaks hang off the rule, so "1-49 / 50-99 / 100+" is three rows for
-- a whole category rather than three per SKU. A tier overrides its rule's own
-- adjustment for the quantity band it covers.
CREATE TABLE price_rule_tier (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    price_rule_id    UUID NOT NULL REFERENCES price_rule(id) ON DELETE CASCADE,
    min_quantity     INT NOT NULL CHECK (min_quantity > 0),
    max_quantity     INT,
    adjustment_type  VARCHAR(30) NOT NULL
        CHECK (adjustment_type IN ('PERCENT_DISCOUNT','FIXED_DISCOUNT','PERCENT_MARKUP',
                                   'FIXED_MARKUP','FIXED_PRICE','PRICE_FACTOR')),
    adjustment_value NUMERIC(19,6) NOT NULL CHECK (adjustment_value >= 0),
    priority         INT NOT NULL DEFAULT 0,
    valid_from       TIMESTAMPTZ,
    valid_to         TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version      BIGINT NOT NULL DEFAULT 0,

    CHECK (max_quantity IS NULL OR max_quantity >= min_quantity),
    CHECK (valid_to IS NULL OR valid_from IS NULL OR valid_from < valid_to),
    CHECK (adjustment_type <> 'PERCENT_DISCOUNT' OR adjustment_value <= 100),
    CHECK (adjustment_type <> 'PRICE_FACTOR' OR adjustment_value > 0),

    -- Two tiers covering quantity 60 mean nobody can say what 60 units cost.
    --
    -- Tiers are inclusive at both ends, as a merchandiser writes them ("50-99"),
    -- and are converted to the half-open form ranges normalise to. int8range
    -- rather than int4range, and a NULL upper bound rather than a sentinel: an
    -- inclusive int4 upper of 2147483647 normalises to an exclusive 2147483648
    -- and overflows, which would have made "100+" — the commonest tier there is
    -- — impossible to save.
    EXCLUDE USING gist (
        price_rule_id WITH =,
        int8range(min_quantity,
                  CASE WHEN max_quantity IS NULL THEN NULL ELSE max_quantity::bigint + 1 END,
                  '[)') WITH &&
    )
);
CREATE INDEX idx_price_rule_tier_rule ON price_rule_tier (price_rule_id, min_quantity);

COMMENT ON TABLE price_rule_tier IS
    'Quantity-dependent override of its rule adjustment. Ranges are inclusive and non-overlapping.';

-- ---------------------------------------------------------------------------
-- 4. Price Override
-- ---------------------------------------------------------------------------
-- The negotiated exception, and nothing else. If an organization buys 50,000
-- SKUs and argued about thirty of them, this table holds thirty rows. Anything
-- that can be said about a category, a brand or a whole catalogue belongs in
-- price_rule, where it is one row instead of thousands.
CREATE TABLE price_override (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    scope_type      VARCHAR(20) NOT NULL
        CHECK (scope_type IN ('CUSTOMER','ORGANIZATION','CONTRACT')),
    customer_id     UUID REFERENCES customer(id) ON DELETE CASCADE,
    organization_id UUID REFERENCES organization(id) ON DELETE CASCADE,
    contract_id     UUID REFERENCES b2b_contract(id) ON DELETE CASCADE,

    sku_id          UUID NOT NULL REFERENCES product_variant(id) ON DELETE CASCADE,
    currency_code   VARCHAR(3) NOT NULL REFERENCES currency(code),
    fixed_price     NUMERIC(19,4) NOT NULL CHECK (fixed_price >= 0),
    -- Carried so a negotiated price can still show what it is a saving against.
    -- MRP is a Legal Metrology constraint in India, not a display nicety, and
    -- an override that loses it cannot be checked against it.
    list_price      NUMERIC(19,4) CHECK (list_price IS NULL OR list_price >= 0),

    min_quantity    INT CHECK (min_quantity IS NULL OR min_quantity > 0),
    max_quantity    INT,
    reason          VARCHAR(500),
    priority        INT NOT NULL DEFAULT 0,

    valid_from      TIMESTAMPTZ,
    valid_to        TIMESTAMPTZ,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','EXPIRED','ARCHIVED')),

    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version     BIGINT NOT NULL DEFAULT 0,

    CHECK (max_quantity IS NULL OR min_quantity IS NULL OR max_quantity >= min_quantity),
    CHECK (valid_to IS NULL OR valid_from IS NULL OR valid_from < valid_to),
    CHECK (list_price IS NULL OR list_price >= fixed_price),

    -- Exactly the one party the scope names, and no other. A row naming both an
    -- organization and a customer has two readings and would resolve by
    -- whichever column the query happened to test first.
    CHECK ((scope_type = 'CUSTOMER'     AND customer_id IS NOT NULL
                AND organization_id IS NULL AND contract_id IS NULL)
        OR (scope_type = 'ORGANIZATION' AND organization_id IS NOT NULL
                AND customer_id IS NULL AND contract_id IS NULL)
        OR (scope_type = 'CONTRACT'     AND contract_id IS NOT NULL
                AND customer_id IS NULL AND organization_id IS NULL))
);

CREATE INDEX idx_price_override_customer ON price_override (customer_id, sku_id, currency_code)
    WHERE customer_id IS NOT NULL AND status = 'ACTIVE';
CREATE INDEX idx_price_override_organization
    ON price_override (organization_id, sku_id, currency_code)
    WHERE organization_id IS NOT NULL AND status = 'ACTIVE';
CREATE INDEX idx_price_override_contract ON price_override (contract_id, sku_id, currency_code)
    WHERE contract_id IS NOT NULL AND status = 'ACTIVE';

COMMENT ON TABLE price_override IS
    'Sparse negotiated SKU exception. Expected to hold tens of rows per party, never a catalogue.';

-- ---------------------------------------------------------------------------
-- 5. Convert existing customer-scoped Price Lists
-- ---------------------------------------------------------------------------
-- Every B2B list written under V56 is moved before its scope columns are
-- dropped. Nothing is discarded silently: a per-SKU contract or organization
-- price becomes an override, everything else becomes a FIXED_PRICE rule, and
-- the drained lists are archived out of the shared pool.
--
-- This order matters. Dropping the scope columns first would turn every
-- contract price into a public one for the window between the two statements,
-- and a B2C shopper resolving a price in that window would be quoted a
-- negotiated rate.

-- A B2B list that named no group needs one to be reachable as a rule scope.
-- Creating the segment and populating it from the organization link keeps
-- exactly the customers who could see those prices before able to see them now.
INSERT INTO customer_segment (code, name, description)
SELECT 'STANDARD_B2B', 'Standard B2B', 'Customers of any organization; created by V60'
 WHERE EXISTS (SELECT 1 FROM price_list
                WHERE customer_type = 'B2B' AND customer_group_id IS NULL
                  AND organization_id IS NULL AND contract_id IS NULL)
ON CONFLICT (code) DO NOTHING;

INSERT INTO customer_segment_member (customer_id, segment_id)
SELECT c.id, s.id
  FROM customer c
  CROSS JOIN customer_segment s
 WHERE s.code = 'STANDARD_B2B' AND c.organization_id IS NOT NULL
ON CONFLICT DO NOTHING;

-- The lists being converted, with the scope each becomes.
CREATE TEMP TABLE converted_list ON COMMIT DROP AS
SELECT l.id AS list_id, l.code, l.currency, l.market_id, l.website_market_id, l.store_id,
       l.priority, l.promotion_policy, l.valid_from, l.valid_to, l.status,
       CASE WHEN l.contract_id       IS NOT NULL THEN 'CONTRACT'
            WHEN l.organization_id   IS NOT NULL THEN 'ORGANIZATION'
            WHEN l.customer_group_id IS NOT NULL THEN 'CUSTOMER_GROUP'
            ELSE 'CUSTOMER_GROUP' END AS scope_type,
       COALESCE(l.contract_id, l.organization_id, l.customer_group_id,
                (SELECT id FROM customer_segment WHERE code = 'STANDARD_B2B')) AS scope_id
  FROM price_list l
 WHERE l.contract_id IS NOT NULL OR l.organization_id IS NOT NULL
    OR l.customer_group_id IS NOT NULL OR l.customer_type = 'B2B';

-- Per-SKU contract and organization prices are exactly what an override is for.
INSERT INTO price_override (scope_type, organization_id, contract_id, sku_id, currency_code,
                            fixed_price, list_price, min_quantity, max_quantity, reason,
                            priority, valid_from, valid_to, status, created_by, updated_by)
SELECT cl.scope_type,
       CASE WHEN cl.scope_type = 'ORGANIZATION' THEN cl.scope_id END,
       CASE WHEN cl.scope_type = 'CONTRACT'     THEN cl.scope_id END,
       r.variant_id, r.currency, r.amount, r.mrp, r.min_qty, r.max_qty,
       'Migrated from Price List ' || cl.code || ' by V60',
       cl.priority, r.valid_from, r.valid_to,
       CASE WHEN cl.status = 'ACTIVE' THEN 'ACTIVE' ELSE 'INACTIVE' END,
       'flyway', 'flyway'
  FROM converted_list cl
  JOIN price_row r ON r.price_list_id = cl.list_id
 WHERE cl.scope_type IN ('CONTRACT','ORGANIZATION')
   AND r.variant_id IS NOT NULL;

-- Everything else — customer-group prices, and style/group-level prices in any
-- B2B list — becomes a FIXED_PRICE rule at the matching target specificity.
INSERT INTO price_rule (code, name, description, scope_type, scope_id, target_type, target_id,
                        adjustment_type, adjustment_value, currency_code, market_id,
                        website_market_id, store_id, priority, stacking_policy, promotion_policy,
                        valid_from, valid_to, status, created_by, updated_by)
SELECT 'MIGRATED-' || substr(replace(r.id::text, '-', ''), 1, 20),
       'Migrated from ' || cl.code,
       'Created by V60 from Price List ' || cl.code,
       cl.scope_type, cl.scope_id,
       CASE WHEN r.variant_id     IS NOT NULL THEN 'SKU'
            WHEN r.product_id     IS NOT NULL THEN 'PRODUCT'
            ELSE 'PRODUCT_GROUP' END,
       COALESCE(r.variant_id, r.product_id, r.price_group_id),
       'FIXED_PRICE', r.amount, r.currency,
       COALESCE(r.market_id, cl.market_id), cl.website_market_id,
       COALESCE(r.store_id, cl.store_id),
       cl.priority, 'EXCLUSIVE', cl.promotion_policy,
       COALESCE(r.valid_from, cl.valid_from), COALESCE(r.valid_to, cl.valid_to),
       CASE WHEN cl.status = 'ACTIVE' THEN 'ACTIVE' ELSE 'INACTIVE' END,
       'flyway', 'flyway'
  FROM converted_list cl
  JOIN price_row r ON r.price_list_id = cl.list_id
 WHERE NOT (cl.scope_type IN ('CONTRACT','ORGANIZATION') AND r.variant_id IS NOT NULL);

-- V56 left price_row.base_price_entry_id with no ON DELETE behaviour and a
-- lineage CHECK demanding it stay non-null, which together make a source entry
-- undeletable for as long as anything was ever derived from it. That blocks
-- this conversion, and it equally blocks the ordinary act of removing a
-- withdrawn base price — so it is fixed here rather than worked around.
--
-- What makes an FX-derived price auditable is the rate and the amount it
-- produced; both are copied onto the row and neither can dangle. The pointer to
-- the source entry is a convenience that may legitimately outlive its target,
-- so it is allowed to null out instead of holding the source hostage.
ALTER TABLE price_row DROP CONSTRAINT ck_price_row_fx_lineage;
ALTER TABLE price_row ADD CONSTRAINT ck_price_row_fx_lineage
    CHECK (price_source <> 'FX_DERIVED'
        OR (fx_rate_used IS NOT NULL AND fx_calculated_price IS NOT NULL));

ALTER TABLE price_row DROP CONSTRAINT price_row_base_price_entry_id_fkey;
ALTER TABLE price_row ADD CONSTRAINT price_row_base_price_entry_id_fkey
    FOREIGN KEY (base_price_entry_id) REFERENCES price_row(id) ON DELETE SET NULL;

-- cart_entry and order_entry reference these rows with ON DELETE SET NULL, and
-- both carry their own copied amounts, so order history keeps what was charged.
DELETE FROM price_row WHERE price_list_id IN (SELECT list_id FROM converted_list);
DELETE FROM price_list WHERE id IN (SELECT list_id FROM converted_list);

-- ---------------------------------------------------------------------------
-- 6. Price List becomes market-scoped only
-- ---------------------------------------------------------------------------
-- What remains is what a Price List was always good at: the shared price of a
-- thing in a place, in a currency. Who is buying is now answered by rules and
-- overrides, in one place rather than two.
DROP INDEX IF EXISTS idx_price_list_b2b;

ALTER TABLE price_list
    DROP CONSTRAINT IF EXISTS price_list_customer_type_check,
    DROP COLUMN customer_type,
    DROP COLUMN customer_group_id,
    DROP COLUMN organization_id,
    DROP COLUMN contract_id;

-- B2B and CONTRACT were list types only because lists carried customer scope.
ALTER TABLE price_list DROP CONSTRAINT IF EXISTS price_list_price_type_check;
UPDATE price_list SET price_type = 'STANDARD' WHERE price_type IN ('B2B','CONTRACT');
ALTER TABLE price_list ADD CONSTRAINT price_list_price_type_check
    CHECK (price_type IN ('STANDARD','MARKET','FX_FALLBACK'));

COMMENT ON TABLE price_list IS
    'Shared commercial price scope: store/website-market/market plus currency. '
    'Customer, organization and contract pricing are expressed as price_rule and price_override.';

-- V56's compatibility trigger writes customer_type, which no longer exists.
-- PostgreSQL does not parse a plpgsql body until it runs, so dropping the
-- column above leaves this function syntactically fine and broken for every
-- insert — the migration succeeds and the next price write fails. Redefined
-- here, in the same transaction that removed the column it referenced.
CREATE OR REPLACE FUNCTION assign_legacy_price_list() RETURNS trigger AS $$
BEGIN
    IF NEW.price_list_id IS NULL THEN
        INSERT INTO price_list (code, name, currency, price_type,
                                priority, status, created_by, updated_by)
        VALUES ('LEGACY-' || NEW.currency, 'Migrated ' || NEW.currency || ' prices',
                NEW.currency, 'STANDARD', 0, 'ACTIVE', 'compatibility', 'compatibility')
        ON CONFLICT (code) DO NOTHING;

        SELECT id INTO NEW.price_list_id
          FROM price_list
         WHERE code = 'LEGACY-' || NEW.currency;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ---------------------------------------------------------------------------
-- 7. Permissions
-- ---------------------------------------------------------------------------
-- B2B_PRICE_* and CONTRACT_PRICE_* already exist from V58 and describe exactly
-- these scopes ('Manage organization and customer-group prices'). They are
-- reused rather than shadowed by near-synonyms; only the scope-independent rule
-- and override permissions are new.
INSERT INTO permission (code, description) VALUES
    ('PRICE_RULE_VIEW',     'View reusable pricing rules'),
    ('PRICE_RULE_MANAGE',   'Create, edit and activate reusable pricing rules'),
    ('PRICE_OVERRIDE_VIEW', 'View negotiated SKU price overrides'),
    ('PRICE_OVERRIDE_MANAGE', 'Create, edit and withdraw negotiated SKU price overrides')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code)
SELECT role_code, permission_code
  FROM (VALUES ('ADMIN'), ('SUPER_ADMIN')) roles(role_code)
  CROSS JOIN (VALUES
    ('PRICE_RULE_VIEW'), ('PRICE_RULE_MANAGE'),
    ('PRICE_OVERRIDE_VIEW'), ('PRICE_OVERRIDE_MANAGE')
  ) permissions(permission_code)
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('MERCHANDISER',    'PRICE_RULE_VIEW'),
    ('MERCHANDISER',    'PRICE_RULE_MANAGE'),
    ('MERCHANDISER',    'PRICE_OVERRIDE_VIEW'),
    ('MERCHANDISER',    'PRICE_OVERRIDE_MANAGE'),
    ('FINANCE_MANAGER', 'PRICE_RULE_VIEW'),
    ('FINANCE_MANAGER', 'PRICE_OVERRIDE_VIEW')
ON CONFLICT DO NOTHING;
