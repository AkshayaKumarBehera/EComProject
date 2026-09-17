-- V36 — The rest of the WebsiteMarket configuration model.
--
-- Builds on V35, which established market / market_country / website_market and
-- the currency and language overrides. This adds the four remaining override
-- sets (payment, delivery, warehouse, promotion), gives country its reference
-- table, and closes two relationships the model was missing: a website's default
-- market and a store's brand.
--
-- OVERRIDE SEMANTICS, uniform across all six child tables:
--   no rows                      -> inherit the parent's set
--   rows present, all disabled   -> deliberately offer nothing
-- Those are different states and the resolver must distinguish them, which is
-- why "Reset to Website Default" deletes rows rather than copying the parent's
-- values down. Copying would look identical in the UI and behave differently
-- forever after, because the child would stop tracking the parent.
--
-- Every reference below is a bare UUID FK, never a Java-level association: the
-- store module depends only on `shared`, and `catalog` depends on `store`, so
-- store can never import catalog, pricing, inventory, payment or promotion
-- types without inverting the module graph.

-- ---------------------------------------------------------------- country
-- V35 constrained country_code with a regex because no reference table existed.
-- A regex accepts 'ZZ'; a foreign key does not.
CREATE TABLE country (
    code       VARCHAR(2) PRIMARY KEY,
    name       VARCHAR(80) NOT NULL,
    active     BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Only what this platform trades in or references today. A full ISO-3166 seed
-- would be reference data nobody has verified.
INSERT INTO country (code, name) VALUES
    ('IN', 'India'), ('US', 'United States'), ('GB', 'United Kingdom'),
    ('CA', 'Canada'), ('AE', 'United Arab Emirates'), ('SG', 'Singapore'),
    ('AU', 'Australia'), ('DE', 'Germany'), ('FR', 'France')
ON CONFLICT (code) DO NOTHING;

-- Any country already assigned to a market must exist before the FK is added.
-- Inserted as its own code rather than skipped: dropping an existing assignment
-- silently would lose configuration somebody made deliberately.
INSERT INTO country (code, name)
SELECT DISTINCT mc.country_code, mc.country_code
  FROM market_country mc
 WHERE NOT EXISTS (SELECT 1 FROM country c WHERE c.code = mc.country_code);

ALTER TABLE market_country
    ADD CONSTRAINT market_country_country_fkey
    FOREIGN KEY (country_code) REFERENCES country(code);

-- market.country became the market's DEFAULT country in V35's model (a market
-- may cover several). Point it at the reference table too.
INSERT INTO country (code, name)
SELECT DISTINCT m.country, m.country FROM market m
 WHERE m.country IS NOT NULL
   AND NOT EXISTS (SELECT 1 FROM country c WHERE c.code = m.country);

ALTER TABLE market
    ADD CONSTRAINT market_default_country_fkey
    FOREIGN KEY (country) REFERENCES country(code);

-- ------------------------------------------- website_market payment methods
-- Restricts the website's payment set for this market. A market may narrow the
-- parent set but never widen it — the store holds the merchant accounts, so
-- enabling a gateway the store has no account for would pass configuration and
-- fail at checkout. The subset rule is enforced in the service, at write time.
CREATE TABLE website_market_payment_method (
    website_market_id   UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    merchant_account_id UUID NOT NULL REFERENCES merchant_account(id),
    enabled             BOOLEAN NOT NULL DEFAULT true,
    display_order       SMALLINT NOT NULL DEFAULT 0,
    PRIMARY KEY (website_market_id, merchant_account_id)
);

CREATE INDEX idx_wm_payment_order
    ON website_market_payment_method (website_market_id, display_order);

-- ------------------------------------------ website_market delivery methods
CREATE TABLE website_market_delivery_method (
    website_market_id UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    delivery_mode_id  UUID NOT NULL REFERENCES delivery_mode(id),
    enabled           BOOLEAN NOT NULL DEFAULT true,
    display_order     SMALLINT NOT NULL DEFAULT 0,
    PRIMARY KEY (website_market_id, delivery_mode_id)
);

CREATE INDEX idx_wm_delivery_order
    ON website_market_delivery_method (website_market_id, display_order);

-- ----------------------------------------------- website_market warehouses
-- Restricts which of the store's warehouses source this market, and in what
-- order. Higher priority sources first, matching store_warehouse's existing
-- convention rather than inverting it for one table.
CREATE TABLE website_market_warehouse (
    website_market_id    UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    warehouse_id         UUID NOT NULL REFERENCES warehouse(id),
    enabled              BOOLEAN NOT NULL DEFAULT true,
    fulfillment_priority SMALLINT NOT NULL DEFAULT 0,
    PRIMARY KEY (website_market_id, warehouse_id)
);

CREATE INDEX idx_wm_warehouse_priority
    ON website_market_warehouse (website_market_id, fulfillment_priority DESC);

-- ----------------------------------------------- website_market promotions
-- Assignment, never duplication: one promotion definition runs in many markets.
CREATE TABLE website_market_promotion (
    website_market_id UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    promotion_id      UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    enabled           BOOLEAN NOT NULL DEFAULT true,
    priority          SMALLINT NOT NULL DEFAULT 0,
    PRIMARY KEY (website_market_id, promotion_id)
);

CREATE INDEX idx_wm_promotion_priority
    ON website_market_promotion (website_market_id, priority DESC);

-- ------------------------------------------------ website default market
-- What a request resolves to when nothing else selects a market. Kept as a
-- column as well as website_market.is_default so a reader holding a website can
-- reach its default without scanning that website's markets; the service keeps
-- the two in step.
ALTER TABLE website ADD COLUMN default_market_id UUID REFERENCES market(id);

-- ---------------------------------------------------------------- brand
-- Brand 1:N Store. The brand table already existed and nothing pointed at it
-- from store. Nullable because existing stores have no brand and inventing one
-- during a deployment would be worse than leaving it unset.
ALTER TABLE store ADD COLUMN brand_id UUID REFERENCES brand(id);
CREATE INDEX idx_store_brand ON store (brand_id);

COMMENT ON TABLE website_market_payment_method IS
    'Per-market payment override. No rows means inherit the website set; rows all disabled means offer none.';
COMMENT ON TABLE website_market_warehouse IS
    'Per-market sourcing override. fulfillment_priority is descending, matching store_warehouse.';
