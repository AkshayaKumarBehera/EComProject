-- ============================================================================
-- Phase 4 — Target Platform PostgreSQL Schema (V1, Flyway-style)
-- Multi-store Indian fashion-commerce platform (Spring Boot / JPA target)
--
-- Derived from the Phase 1+2 discovery of SAP Commerce OOTB mechanisms
-- (bin/platform + bin/modules only; bin/custom excluded). This is a
-- capability-driven design, NOT a mechanical ItemType -> table conversion.
--
-- Conventions:
--   * UUID primary keys: id UUID DEFAULT gen_random_uuid() (pgcrypto/pg14+).
--   * snake_case, singular table names.
--   * Audit columns on every mutable business table:
--       created_at / updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
--       row_version BIGINT NOT NULL DEFAULT 0   (JPA @Version optimistic lock)
--   * Enums as VARCHAR + CHECK constraints (cheaper to evolve via Flyway than
--     native Postgres enum types).
--   * Money: NUMERIC(19,4) + ISO currency VARCHAR(3). Rates: NUMERIC(7,4).
--   * Locales: BCP-47 text codes (e.g. 'en-IN', 'hi-IN').
--   * JSONB only where content is genuinely dynamic by design:
--     rule condition/action trees, flex CMS component payloads,
--     gateway property bags, saga state, webhook payloads.
--   * Localized content: companion *_translation tables keyed
--     (owner_id, locale) — the hybris localized-attribute pattern, normalized.
--   * FKs are declared inline; the few circular references are added at the
--     end via ALTER TABLE.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ============================================================================
-- 1. STORE & LOCALE CONTEXT
--    (SAP pattern kept: BaseSite/BaseStore request-scoped context incl.
--     per-store fulfilment process variant via order_process_code)
-- ============================================================================

CREATE TABLE currency (
    code            VARCHAR(3) PRIMARY KEY,          -- ISO 4217, e.g. 'INR'
    display_digits  SMALLINT NOT NULL DEFAULT 2
);

CREATE TABLE locale (
    code            VARCHAR(20) PRIMARY KEY,      -- BCP-47, e.g. 'hi-IN'
    name            VARCHAR(80) NOT NULL,
    active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE store (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                VARCHAR(60) NOT NULL UNIQUE,
    name                VARCHAR(120) NOT NULL,
    default_locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    default_currency    VARCHAR(3) NOT NULL REFERENCES currency(code),
    country             VARCHAR(2) NOT NULL DEFAULT 'IN',
    timezone            VARCHAR(40) NOT NULL DEFAULT 'Asia/Kolkata',
    net_pricing         BOOLEAN NOT NULL DEFAULT FALSE,   -- gross (MRP-incl-GST) default for India B2C
    order_process_code  VARCHAR(60) NOT NULL DEFAULT 'default-order-process',
    return_window_days  INT NOT NULL DEFAULT 7,           -- spike B-1: measured from delivery, per-store
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE store_locale (
    store_id    UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    position    SMALLINT NOT NULL DEFAULT 0,
    PRIMARY KEY (store_id, locale)
);

CREATE TABLE store_currency (
    store_id    UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    currency    VARCHAR(3) NOT NULL REFERENCES currency(code),
    PRIMARY KEY (store_id, currency)
);

-- ============================================================================
-- 2. IDENTITY & CUSTOMER CONTEXT
--    (SAP patterns kept: guest->registered conversion, address book with
--     order-time snapshot, consent tracking (DPDP Act), customer segments
--     as first-class entities replacing hybris dynamic-enum price groups.
--     B2B room reserved: organization is minimal, customer.organization_id
--     nullable — full org/approval engine is DEFERRED.)
-- ============================================================================

CREATE TABLE organization (               -- reserved B2B extension point
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,
    name        VARCHAR(160) NOT NULL,
    parent_id   UUID REFERENCES organization(id),
    path        VARCHAR(1000) NOT NULL DEFAULT '/',   -- materialized path (OrgUnit pattern)
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE customer (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email                       VARCHAR(254) NOT NULL,
    phone                       VARCHAR(20),
    password_hash               VARCHAR(200),             -- NULL for guest / social-only
    customer_type               VARCHAR(20) NOT NULL DEFAULT 'REGISTERED'
        CHECK (customer_type IN ('REGISTERED','GUEST')),
    status                      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','DISABLED','CLOSED')),
    first_name                  VARCHAR(80),
    last_name                   VARCHAR(80),
    preferred_locale            VARCHAR(20) REFERENCES locale(code),
    registered_store_id         UUID REFERENCES store(id),
    organization_id             UUID REFERENCES organization(id),  -- B2B reserved
    default_shipping_address_id UUID,     -- FK added post-hoc (circular)
    default_billing_address_id  UUID,     -- FK added post-hoc (circular)
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version                 BIGINT NOT NULL DEFAULT 0
);
-- registered emails unique; guests may repeat an email
CREATE UNIQUE INDEX uq_customer_email_registered
    ON customer (lower(email)) WHERE customer_type = 'REGISTERED';
CREATE INDEX idx_customer_phone ON customer (phone);

CREATE TABLE address (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id   UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    label         VARCHAR(40),                       -- 'Home', 'Office'
    recipient_name VARCHAR(160) NOT NULL,
    phone         VARCHAR(20) NOT NULL,
    line1         VARCHAR(200) NOT NULL,
    line2         VARCHAR(200),
    landmark      VARCHAR(120),
    city          VARCHAR(80) NOT NULL,
    state         VARCHAR(80) NOT NULL,
    postal_code   VARCHAR(10) NOT NULL,              -- PIN code
    country       VARCHAR(2) NOT NULL DEFAULT 'IN',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version   BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_address_customer ON address (customer_id);

CREATE TABLE customer_segment (           -- replaces hybris user price/discount groups + target-customer groups
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,
    name        VARCHAR(120) NOT NULL,
    description TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE customer_segment_member (
    customer_id UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    segment_id  UUID NOT NULL REFERENCES customer_segment(id) ON DELETE CASCADE,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (customer_id, segment_id)
);

CREATE TABLE consent_template (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL,
    version     INT NOT NULL DEFAULT 1,
    store_id    UUID REFERENCES store(id),
    title       VARCHAR(200) NOT NULL,
    content     TEXT NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (code, version, store_id)
);

CREATE TABLE customer_consent (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id   UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    template_id   UUID NOT NULL REFERENCES consent_template(id),
    given_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    withdrawn_at  TIMESTAMPTZ
);
CREATE INDEX idx_consent_customer ON customer_consent (customer_id);

-- ============================================================================
-- 3. CATALOG & PRODUCT CONTEXT
--    (SAP patterns kept: schema-less variant axes (GenericVariantProduct ->
--     first-class variant_axis model), classification EAV -> attribute
--     templates scoped per category, typed product references, media
--     renditions (MediaContainer), per-store visibility overlay.
--     SAP pattern dropped: dual Staged/Online row duplication — replaced by
--     status lifecycle + per-store published flag + revision audit.)
-- ============================================================================

CREATE TABLE category (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('DRAFT','ACTIVE','ARCHIVED')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

-- DAG-capable tree (hybris Cat2CatRel: a category may have multiple parents,
-- ordered children) — cross-listing "Party Wear" under two menus
CREATE TABLE category_parent (
    category_id UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    parent_id   UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    position    INT NOT NULL DEFAULT 0,
    PRIMARY KEY (category_id, parent_id),
    CHECK (category_id <> parent_id)
);
CREATE INDEX idx_category_parent_parent ON category_parent (parent_id);

CREATE TABLE category_translation (
    category_id UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    name        VARCHAR(160) NOT NULL,
    description TEXT,
    PRIMARY KEY (category_id, locale)
);

CREATE TABLE brand (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,
    name        VARCHAR(160) NOT NULL,
    logo_media_id UUID,          -- FK added after media
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

-- APPAREL TIER 2 (structural): season is a reference table, not a CHECK enum -
-- a new season must be a data change, never a schema migration.
CREATE TABLE season (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(40) NOT NULL UNIQUE,        -- 'SS26', 'AW26', 'FESTIVE26'
    name        VARCHAR(120) NOT NULL,
    year        SMALLINT,
    starts_on   DATE,
    ends_on     DATE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE product (                    -- the "style" (base product)
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code           VARCHAR(80) NOT NULL UNIQUE,     -- style code
    brand_id       UUID REFERENCES brand(id),
    status         VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','PENDING_APPROVAL','ACTIVE','ARCHIVED')),
    -- APPAREL TIER 2 (structural): low cardinality, present in nearly every PLP
    -- query, drives navigation/URLs/merchandising -> real columns, not EAV
    gender         VARCHAR(20)
        CHECK (gender IN ('WOMEN','MEN','UNISEX','GIRLS','BOYS','BABY')),
    age_group      VARCHAR(20)
        CHECK (age_group IN ('ADULT','TEEN','KIDS','INFANT')),
    season_id      UUID REFERENCES season(id),
    -- denormalised review aggregates for PLP sort/filter (source of truth: product_review)
    average_rating NUMERIC(3,2) CHECK (average_rating BETWEEN 0 AND 5),
    review_count   INT NOT NULL DEFAULT 0,
    online_from    TIMESTAMPTZ,
    online_to      TIMESTAMPTZ,
    tax_class_id   UUID,                  -- FK added after tax_class
    price_group_id UUID,                  -- FK added after price_group
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version    BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_status ON product (status);
CREATE INDEX idx_product_brand ON product (brand_id);
CREATE INDEX idx_product_gender_age ON product (gender, age_group);
CREATE INDEX idx_product_season ON product (season_id);
CREATE INDEX idx_product_rating ON product (average_rating DESC NULLS LAST);

CREATE TABLE product_translation (
    product_id  UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    name        VARCHAR(255) NOT NULL,
    summary     TEXT,
    description TEXT,
    PRIMARY KEY (product_id, locale)
);

CREATE TABLE product_category (
    product_id  UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    position    INT NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id, category_id)
);
CREATE INDEX idx_product_category_cat ON product_category (category_id);

-- Per-store visibility overlay (shared master catalog, store-scoped publish)
CREATE TABLE product_store (
    product_id   UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    visible      BOOLEAN NOT NULL DEFAULT TRUE,
    published_at TIMESTAMPTZ,
    PRIMARY KEY (product_id, store_id)
);

-- ---- Collections (APPAREL TIER 2) ----------------------------------------
-- Distinct from category: category is TAXONOMY ("Women > Dresses"),
-- collection is MERCHANDISING ("Festive Edit 26"). A product has one taxonomy
-- home but belongs to many collections, each with its own launch window.
CREATE TABLE collection (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code          VARCHAR(80) NOT NULL UNIQUE,
    season_id     UUID REFERENCES season(id),
    collection_type VARCHAR(20) NOT NULL DEFAULT 'SEASONAL'
        CHECK (collection_type IN ('SEASONAL','CAMPAIGN','CAPSULE','COLLAB','EVERGREEN')),
    status        VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','ARCHIVED')),
    hero_media_id UUID,                      -- FK deferred: media defined later
    launch_at     TIMESTAMPTZ,
    ends_at       TIMESTAMPTZ,
    position      INT NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version   BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_collection_status ON collection (status, launch_at);

CREATE TABLE collection_translation (
    collection_id UUID NOT NULL REFERENCES collection(id) ON DELETE CASCADE,
    locale        VARCHAR(20) NOT NULL REFERENCES locale(code),
    name          VARCHAR(200) NOT NULL,
    description   TEXT,
    seo_title     VARCHAR(200),
    seo_description VARCHAR(400),
    PRIMARY KEY (collection_id, locale)
);

CREATE TABLE product_collection (
    product_id    UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    collection_id UUID NOT NULL REFERENCES collection(id) ON DELETE CASCADE,
    position      INT NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id, collection_id)
);
CREATE INDEX idx_product_collection_coll ON product_collection (collection_id);

CREATE TABLE collection_store (
    collection_id UUID NOT NULL REFERENCES collection(id) ON DELETE CASCADE,
    store_id      UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    PRIMARY KEY (collection_id, store_id)
);

-- ---- Variant axes (size / color / fit ...) -- data-driven, no schema change
CREATE TABLE variant_axis (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,      -- 'size', 'color'
    position    INT NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE variant_axis_translation (
    axis_id UUID NOT NULL REFERENCES variant_axis(id) ON DELETE CASCADE,
    locale  VARCHAR(20) NOT NULL REFERENCES locale(code),
    name    VARCHAR(80) NOT NULL,
    PRIMARY KEY (axis_id, locale)
);

CREATE TABLE variant_axis_value (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    axis_id     UUID NOT NULL REFERENCES variant_axis(id) ON DELETE CASCADE,
    code        VARCHAR(60) NOT NULL,             -- 'XL', 'crimson-red'
    position    INT NOT NULL DEFAULT 0,           -- ordered (VariantValueCategory.sequence)
    UNIQUE (axis_id, code)
);

CREATE TABLE variant_axis_value_translation (
    value_id UUID NOT NULL REFERENCES variant_axis_value(id) ON DELETE CASCADE,
    locale   VARCHAR(20) NOT NULL REFERENCES locale(code),
    name     VARCHAR(80) NOT NULL,
    PRIMARY KEY (value_id, locale)
);

CREATE TABLE product_variant (            -- the SKU: independently priceable & stockable
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id  UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    sku         VARCHAR(80) NOT NULL UNIQUE,
    ean         VARCHAR(20),
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','DISCONTINUED')),
    position    INT NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_variant_product ON product_variant (product_id);

CREATE TABLE product_variant_axis_value (
    variant_id    UUID NOT NULL REFERENCES product_variant(id) ON DELETE CASCADE,
    axis_id       UUID NOT NULL REFERENCES variant_axis(id),
    axis_value_id UUID NOT NULL REFERENCES variant_axis_value(id),
    PRIMARY KEY (variant_id, axis_id)      -- one value per axis per SKU
);

-- ---- Attribute templates (classification EAV, scoped per category) --------
CREATE TABLE attribute_definition (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code         VARCHAR(80) NOT NULL UNIQUE,     -- 'fabric', 'fit', 'occasion'
    data_type    VARCHAR(20) NOT NULL
        CHECK (data_type IN ('STRING','NUMBER','BOOLEAN','ENUM','DATE')),
    multi_valued BOOLEAN NOT NULL DEFAULT FALSE,
    localized    BOOLEAN NOT NULL DEFAULT FALSE,
    facetable    BOOLEAN NOT NULL DEFAULT FALSE,  -- feeds search facets (single source of truth)
    searchable   BOOLEAN NOT NULL DEFAULT FALSE,
    unit         VARCHAR(20),
    position     INT NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version  BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE attribute_definition_translation (
    attribute_id UUID NOT NULL REFERENCES attribute_definition(id) ON DELETE CASCADE,
    locale       VARCHAR(20) NOT NULL REFERENCES locale(code),
    name         VARCHAR(120) NOT NULL,
    PRIMARY KEY (attribute_id, locale)
);

-- template scoping: which attributes a category's products carry
-- (ClassAttributeAssignment analog: "Saree" ≠ "Sneaker" attribute sets)
CREATE TABLE category_attribute (
    category_id  UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    attribute_id UUID NOT NULL REFERENCES attribute_definition(id) ON DELETE CASCADE,
    mandatory    BOOLEAN NOT NULL DEFAULT FALSE,
    position     INT NOT NULL DEFAULT 0,
    PRIMARY KEY (category_id, attribute_id)
);

CREATE TABLE attribute_option (           -- enum-typed attribute values ('Cotton','Silk')
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    attribute_id UUID NOT NULL REFERENCES attribute_definition(id) ON DELETE CASCADE,
    code         VARCHAR(80) NOT NULL,
    position     INT NOT NULL DEFAULT 0,
    UNIQUE (attribute_id, code)
);

CREATE TABLE attribute_option_translation (
    option_id UUID NOT NULL REFERENCES attribute_option(id) ON DELETE CASCADE,
    locale    VARCHAR(20) NOT NULL REFERENCES locale(code),
    label     VARCHAR(120) NOT NULL,
    PRIMARY KEY (option_id, locale)
);

CREATE TABLE product_attribute_value (    -- the EAV rows (ProductFeature analog)
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id    UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    attribute_id  UUID NOT NULL REFERENCES attribute_definition(id),
    locale        VARCHAR(20) REFERENCES locale(code),   -- NULL = not localized
    string_value  TEXT,
    number_value  NUMERIC(19,4),
    boolean_value BOOLEAN,
    date_value    DATE,
    option_id     UUID REFERENCES attribute_option(id),
    position      INT NOT NULL DEFAULT 0,                -- for multi-valued
    CHECK (num_nonnulls(string_value, number_value, boolean_value, date_value, option_id) = 1)
);
CREATE INDEX idx_pav_product ON product_attribute_value (product_id);
CREATE INDEX idx_pav_attribute ON product_attribute_value (attribute_id, option_id);

-- ---- Media (MediaContainer pattern: one asset, many renditions) -----------
CREATE TABLE media (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    storage_key  VARCHAR(500) NOT NULL,            -- S3/Blob key of the master asset
    mime_type    VARCHAR(80) NOT NULL,
    width        INT,
    height       INT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE media_rendition (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    media_id    UUID NOT NULL REFERENCES media(id) ON DELETE CASCADE,
    format      VARCHAR(40) NOT NULL,              -- 'thumbnail','zoom','hero'
    storage_key VARCHAR(500) NOT NULL,
    width       INT,
    height      INT,
    UNIQUE (media_id, format)
);

CREATE TABLE product_media (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    variant_id UUID REFERENCES product_variant(id) ON DELETE CASCADE,  -- NULL = style-level image
    media_id   UUID NOT NULL REFERENCES media(id),
    usage      VARCHAR(20) NOT NULL DEFAULT 'GALLERY'
        CHECK (usage IN ('GALLERY','THUMBNAIL','SWATCH')),
    position   INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_media_product ON product_media (product_id);

ALTER TABLE brand ADD CONSTRAINT fk_brand_logo
    FOREIGN KEY (logo_media_id) REFERENCES media(id);

-- ---- Typed product-to-product links (ProductReference pattern) ------------
CREATE TABLE product_reference (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_product_id UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    target_product_id UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    reference_type    VARCHAR(30) NOT NULL
        CHECK (reference_type IN ('CROSS_SELL','UP_SELL','SIMILAR','COMPLETE_THE_LOOK','ACCESSORY')),
    position          INT NOT NULL DEFAULT 0,
    active            BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (source_product_id, target_product_id, reference_type)
);

-- ---- Wishlist -------------------------------------------------------------
CREATE TABLE wishlist (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL DEFAULT 'My Wishlist',
    is_default  BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_wishlist_customer ON wishlist (customer_id);

CREATE TABLE wishlist_entry (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    wishlist_id UUID NOT NULL REFERENCES wishlist(id) ON DELETE CASCADE,
    product_id  UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    variant_id  UUID REFERENCES product_variant(id) ON DELETE SET NULL,  -- size may be chosen later
    added_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (wishlist_id, product_id, variant_id)
);

-- ============================================================================
-- 4. PRICING & TAX CONTEXT
--    (SAP pattern kept: europe1 PDTRow dimensional shape —
--     product-or-group x segment x store x currency x qty-break x date-range.
--     Groups are first-class entities, not dynamic enums.)
-- ============================================================================

CREATE TABLE price_group (                -- product-side grouping (PPG analog)
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,
    name        VARCHAR(120) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

ALTER TABLE product ADD CONSTRAINT fk_product_price_group
    FOREIGN KEY (price_group_id) REFERENCES price_group(id);

CREATE TABLE price_row (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- exactly one pricing target:
    variant_id   UUID REFERENCES product_variant(id) ON DELETE CASCADE,
    product_id   UUID REFERENCES product(id) ON DELETE CASCADE,   -- style-level price (all SKUs)
    price_group_id UUID REFERENCES price_group(id) ON DELETE CASCADE,
    -- optional qualifiers (NULL = any):
    segment_id   UUID REFERENCES customer_segment(id) ON DELETE CASCADE,
    store_id     UUID REFERENCES store(id) ON DELETE CASCADE,
    currency     VARCHAR(3) NOT NULL REFERENCES currency(code),
    min_qty      INT NOT NULL DEFAULT 1,            -- quantity break (kept cheaply for future wholesale)
    valid_from   TIMESTAMPTZ,
    valid_to     TIMESTAMPTZ,
    amount       NUMERIC(19,4) NOT NULL,
    mrp          NUMERIC(19,4),                      -- India: strike-through Maximum Retail Price
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version  BIGINT NOT NULL DEFAULT 0,
    CHECK (num_nonnulls(variant_id, product_id, price_group_id) = 1)
);
CREATE INDEX idx_price_variant ON price_row (variant_id, currency, store_id);
CREATE INDEX idx_price_product ON price_row (product_id, currency, store_id);
CREATE INDEX idx_price_group ON price_row (price_group_id, currency, store_id);
CREATE INDEX idx_price_validity ON price_row (valid_from, valid_to);

CREATE TABLE tax_class (                  -- GST slab grouping (ProductTaxGroup analog)
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,        -- 'gst-apparel-standard'
    name        VARCHAR(120) NOT NULL,
    hsn_code    VARCHAR(10),                        -- India HSN classification
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

ALTER TABLE product ADD CONSTRAINT fk_product_tax_class
    FOREIGN KEY (tax_class_id) REFERENCES tax_class(id);

CREATE TABLE tax_rate (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tax_class_id UUID NOT NULL REFERENCES tax_class(id) ON DELETE CASCADE,
    country     VARCHAR(2) NOT NULL DEFAULT 'IN',
    region      VARCHAR(80),                        -- NULL = whole country
    rate        NUMERIC(7,4) NOT NULL,              -- e.g. 0.1200 (12% GST); value-threshold GST
    min_item_value NUMERIC(19,4),                   -- rules (apparel <=1000 vs >1000) supported
    valid_from  TIMESTAMPTZ NOT NULL,
    valid_to    TIMESTAMPTZ
);
CREATE INDEX idx_tax_rate_class ON tax_rate (tax_class_id, valid_from);

-- ============================================================================
-- 5. INVENTORY CONTEXT
--    (needs its own deeper design pass — this is the minimal correct core:
--     per-warehouse stock with reserved counter; reservations expire)
-- ============================================================================

-- A physical retail outlet IS a warehouse with warehouse_type='RETAIL_STORE'.
-- Deliberate: stock levels, reservations and the movement ledger then work
-- identically for a distribution centre and a shop floor - one inventory
-- model, not two. `store` remains the sales channel / storefront brand.
CREATE TABLE warehouse (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code           VARCHAR(60) NOT NULL UNIQUE,
    name           VARCHAR(160) NOT NULL,
    warehouse_type VARCHAR(30) NOT NULL DEFAULT 'DISTRIBUTION_CENTER'
        CHECK (warehouse_type IN ('DISTRIBUTION_CENTER','RETAIL_STORE','DARK_STORE','PARTNER_3PL')),
    pickup_enabled BOOLEAN NOT NULL DEFAULT FALSE,   -- BOPIS capable
    ships_orders   BOOLEAN NOT NULL DEFAULT TRUE,    -- can fulfil delivery orders
    -- address / geo: needed for store locator and nearest-store pickup
    line1          VARCHAR(200),
    line2          VARCHAR(200),
    city           VARCHAR(80),
    state          VARCHAR(80),
    postal_code    VARCHAR(10),
    country        VARCHAR(2) NOT NULL DEFAULT 'IN',
    latitude       NUMERIC(9,6),
    longitude      NUMERIC(9,6),
    phone          VARCHAR(20),
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version    BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_warehouse_pickup ON warehouse (pickup_enabled, active) WHERE pickup_enabled = TRUE;
CREATE INDEX idx_warehouse_geo ON warehouse (latitude, longitude);

-- store-locator opening hours (day_of_week: 0=Sunday .. 6=Saturday)
CREATE TABLE warehouse_opening_hours (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    warehouse_id UUID NOT NULL REFERENCES warehouse(id) ON DELETE CASCADE,
    day_of_week  SMALLINT NOT NULL CHECK (day_of_week BETWEEN 0 AND 6),
    opens_at     TIME,
    closes_at    TIME,
    closed       BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (warehouse_id, day_of_week)
);

CREATE TABLE store_warehouse (            -- sourcing priority per store
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    warehouse_id UUID NOT NULL REFERENCES warehouse(id) ON DELETE CASCADE,
    priority     INT NOT NULL DEFAULT 0,
    PRIMARY KEY (store_id, warehouse_id)
);

-- available-to-promise = quantity_on_hand - quantity_reserved - safety_stock  (spike A-3/A-4)
-- concurrency: conditional atomic decrement + row_version, never pessimistic locks (spike A-2)
CREATE TABLE stock_level (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    variant_id        UUID NOT NULL REFERENCES product_variant(id) ON DELETE CASCADE,
    warehouse_id      UUID NOT NULL REFERENCES warehouse(id) ON DELETE CASCADE,
    quantity_on_hand  INT NOT NULL DEFAULT 0 CHECK (quantity_on_hand >= 0),
    quantity_reserved INT NOT NULL DEFAULT 0 CHECK (quantity_reserved >= 0),
    safety_stock      INT NOT NULL DEFAULT 0 CHECK (safety_stock >= 0),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version       BIGINT NOT NULL DEFAULT 0,
    UNIQUE (variant_id, warehouse_id)
);
CREATE INDEX idx_stock_variant ON stock_level (variant_id);

-- reservations are taken at CHECKOUT INITIATION, not add-to-cart (spike A-1);
-- invariant: quantity_reserved == SUM(HELD + CONFIRMED) for the stock level
CREATE TABLE stock_reservation (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    stock_level_id UUID NOT NULL REFERENCES stock_level(id) ON DELETE CASCADE,
    reference_type VARCHAR(20) NOT NULL CHECK (reference_type IN ('CART','ORDER')),
    reference_id UUID NOT NULL,
    quantity     INT NOT NULL CHECK (quantity > 0),
    status       VARCHAR(20) NOT NULL DEFAULT 'HELD'
        CHECK (status IN ('HELD','CONFIRMED','RELEASED','EXPIRED')),
    expires_at   TIMESTAMPTZ,                      -- TTL sweeper releases HELD past this
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_reservation_ref ON stock_reservation (reference_type, reference_id);
CREATE INDEX idx_reservation_expiry ON stock_reservation (expires_at) WHERE status = 'HELD';

-- append-only movement ledger (spike A-8): the reconciliation backbone.
-- Stock feeds apply as DELTAS; absolute overwrites are only permitted via an
-- audited RECONCILIATION movement, never a direct UPDATE of quantity_on_hand.
CREATE TABLE stock_movement (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    stock_level_id UUID NOT NULL REFERENCES stock_level(id) ON DELETE CASCADE,
    movement_type  VARCHAR(30) NOT NULL
        CHECK (movement_type IN ('RECEIPT','DISPATCH','RETURN_RESTOCK','RETURN_QUARANTINE',
                                 'ADJUSTMENT','RECONCILIATION','DAMAGE','TRANSFER_IN','TRANSFER_OUT')),
    quantity_delta INT NOT NULL,                   -- signed: +receipt, -dispatch
    reference_type VARCHAR(20)                     -- ORDER | RETURN | FEED | MANUAL
        CHECK (reference_type IN ('ORDER','RETURN','FEED','MANUAL')),
    reference_id   UUID,
    actor          VARCHAR(120),                   -- system job, agent id, or feed name
    note           VARCHAR(500),
    occurred_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_movement_stock ON stock_movement (stock_level_id, occurred_at DESC);
CREATE INDEX idx_movement_ref ON stock_movement (reference_type, reference_id);

-- ============================================================================
-- 6. PROMOTION & RULE ENGINE CONTEXT
--    (SAP patterns kept: definition-metadata catalog of condition/action
--     building blocks; authored rule tree; group/priority/max-runs;
--     PromotionResult + consumed entries audit; promotion version history.
--     SAP pattern transformed: rule tree stored as queryable JSONB, not an
--     opaque CLOB; no Drools — a rule interpreter walks the JSON tree.)
-- ============================================================================

CREATE TABLE rule_condition_definition (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code             VARCHAR(80) NOT NULL UNIQUE,   -- 'cart_total','qualifying_products','target_segments','qualifying_coupons'
    category         VARCHAR(60),
    position         INT NOT NULL DEFAULT 0,
    parameter_schema JSONB NOT NULL DEFAULT '{}',   -- JSON-Schema of the parameters (genuinely dynamic)
    evaluator_key    VARCHAR(120) NOT NULL,          -- Spring bean/strategy key
    allows_children  BOOLEAN NOT NULL DEFAULT FALSE, -- AND/OR group nodes
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version      BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE rule_action_definition (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code             VARCHAR(80) NOT NULL UNIQUE,   -- 'order_percentage_discount','free_gift','target_bundle_price'
    category         VARCHAR(60),
    position         INT NOT NULL DEFAULT 0,
    parameter_schema JSONB NOT NULL DEFAULT '{}',
    executor_key     VARCHAR(120) NOT NULL,
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version      BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE rule_group (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,
    name        VARCHAR(120) NOT NULL,
    exclusive   BOOLEAN NOT NULL DEFAULT FALSE,     -- only one rule of the group may fire
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE promotion (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code           VARCHAR(80) NOT NULL UNIQUE,
    status         VARCHAR(20) NOT NULL DEFAULT 'UNPUBLISHED'
        CHECK (status IN ('UNPUBLISHED','PUBLISHED','MODIFIED','INACTIVE','ARCHIVED')),
    priority       INT NOT NULL DEFAULT 500,
    rule_group_id  UUID REFERENCES rule_group(id),
    start_at       TIMESTAMPTZ,
    end_at         TIMESTAMPTZ,
    max_runs_per_order INT,                          -- NULL = unlimited
    conditions     JSONB NOT NULL DEFAULT '[]',      -- authored condition tree (nodes reference definition codes)
    actions        JSONB NOT NULL DEFAULT '[]',
    published_version INT,                           -- currently-live version number
    exclude_from_display BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version    BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_promotion_status ON promotion (status, start_at, end_at);
CREATE INDEX idx_promotion_conditions ON promotion USING gin (conditions);

CREATE TABLE promotion_translation (
    promotion_id  UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    locale        VARCHAR(20) NOT NULL REFERENCES locale(code),
    name          VARCHAR(200) NOT NULL,
    description   TEXT,
    fired_message VARCHAR(500),                      -- storefront "You saved ₹X"
    potential_message VARCHAR(500),                  -- "Add ₹200 more to get..."
    PRIMARY KEY (promotion_id, locale)
);

CREATE TABLE promotion_store (
    promotion_id UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    PRIMARY KEY (promotion_id, store_id)
);

-- RuleCompiler -> CompiledRule artifact. "Compile" here means
-- JSON condition tree -> validated executable plan, NOT -> DRL text.
-- This is a CACHE + publish audit, never the source of truth: it is rebuilt
-- from promotion.conditions/actions on publish, and may be discarded safely.
-- Gives validate-at-publish (instead of failing at evaluation) and warm start.
CREATE TABLE promotion_compiled_rule (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    promotion_id      UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    promotion_version INT NOT NULL,
    compiled_form     JSONB NOT NULL,             -- executable plan
    compiler_version  VARCHAR(40) NOT NULL,       -- detect plans built by an older compiler
    source_checksum   VARCHAR(80) NOT NULL,       -- of conditions+actions; detects drift
    status            VARCHAR(20) NOT NULL DEFAULT 'VALID'
        CHECK (status IN ('VALID','STALE','FAILED')),
    compile_error     TEXT,
    compiled_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (promotion_id, promotion_version)
);
CREATE INDEX idx_compiled_valid ON promotion_compiled_rule (status) WHERE status = 'VALID';

-- Rule templates: seed a new promotion from a known-good shape in the builder.
-- Same JSONB contract as `promotion`, so a template can be instantiated directly.
CREATE TABLE promotion_template (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,
    name        VARCHAR(200) NOT NULL,
    description TEXT,
    category    VARCHAR(60),                       -- 'Seasonal sale', 'Coupon', ...
    conditions  JSONB NOT NULL DEFAULT '[]',
    actions     JSONB NOT NULL DEFAULT '[]',
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE promotion_version (          -- publish history / rollback / result attribution
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    promotion_id  UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    version       INT NOT NULL,
    conditions    JSONB NOT NULL,
    actions       JSONB NOT NULL,
    published_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_by  VARCHAR(120),
    UNIQUE (promotion_id, version)
);

-- derived index: which products/categories a promotion references
-- (ProductForPromotionSourceRule analog — storefront "promotions on this product"
--  without evaluating rules; rebuilt on publish)
CREATE TABLE promotion_product_index (
    promotion_id UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    product_id   UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    excluded     BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (promotion_id, product_id)
);
CREATE INDEX idx_promo_prod_idx_product ON promotion_product_index (product_id);

CREATE TABLE promotion_category_index (
    promotion_id UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    category_id  UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    excluded     BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (promotion_id, category_id)
);

-- results are written against ORDERS (carts get transient evaluation);
-- FKs to orders added after order tables exist (see section 8)
CREATE TABLE promotion_result (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id          UUID NOT NULL,                -- FK added post-hoc
    promotion_id      UUID NOT NULL REFERENCES promotion(id),
    promotion_version INT NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'FIRED'
        CHECK (status IN ('FIRED','POTENTIAL')),
    fired_message     VARCHAR(500),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_promo_result_order ON promotion_result (order_id);

CREATE TABLE promotion_applied_action (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    result_id      UUID NOT NULL REFERENCES promotion_result(id) ON DELETE CASCADE,
    action_type    VARCHAR(40) NOT NULL
        CHECK (action_type IN ('ORDER_ADJUSTMENT','ENTRY_ADJUSTMENT','ADD_GIFT',
                               'DELIVERY_MODE_CHANGE','GIVE_COUPON','MESSAGE')),
    amount         NUMERIC(19,4),
    order_entry_id UUID,                             -- FK added post-hoc
    detail         JSONB NOT NULL DEFAULT '{}'       -- gift product, coupon code given, replaced delivery mode...
);

CREATE TABLE promotion_consumed_entry (   -- PromotionOrderEntryConsumed analog
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    result_id           UUID NOT NULL REFERENCES promotion_result(id) ON DELETE CASCADE,
    order_entry_id      UUID NOT NULL,               -- FK added post-hoc
    quantity            INT NOT NULL,
    adjusted_unit_price NUMERIC(19,4) NOT NULL
);

-- ============================================================================
-- 7. COUPON CONTEXT
--    (SAP pattern kept: coupon = identity/eligibility object, NOT a discount;
--     activates promotions via the 'qualifying_coupons' rule condition.
--     Applied codes are normalized rows, never a string collection.)
-- ============================================================================

CREATE TABLE code_generation_config (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            VARCHAR(60) NOT NULL UNIQUE,
    separator       CHAR(1) NOT NULL DEFAULT '-',
    part_count      SMALLINT NOT NULL DEFAULT 4,
    part_length     SMALLINT NOT NULL DEFAULT 4,
    alphabet        VARCHAR(64) NOT NULL,
    signing_key_ref VARCHAR(200) NOT NULL            -- vault/KMS reference, never the key itself
);

CREATE TABLE coupon (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code           VARCHAR(80) NOT NULL UNIQUE,      -- couponId; for SINGLE_CODE this IS the redeemable code
    name           VARCHAR(160) NOT NULL,
    coupon_type    VARCHAR(20) NOT NULL
        CHECK (coupon_type IN ('SINGLE_CODE','MULTI_CODE')),
    active         BOOLEAN NOT NULL DEFAULT FALSE,
    start_at       TIMESTAMPTZ,
    end_at         TIMESTAMPTZ,
    max_total_redemptions        INT,                -- NULL = unlimited
    max_redemptions_per_customer INT DEFAULT 1,
    generation_config_id UUID REFERENCES code_generation_config(id),  -- MULTI_CODE only
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version    BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE coupon_generated_batch (     -- codes are signature-verified, not stored row-per-code
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coupon_id    UUID NOT NULL REFERENCES coupon(id) ON DELETE CASCADE,
    quantity     INT NOT NULL,
    storage_key  VARCHAR(500),                       -- exported code file for campaign distribution
    generated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE coupon_promotion (           -- which promotion(s) a coupon activates
    coupon_id    UUID NOT NULL REFERENCES coupon(id) ON DELETE CASCADE,
    promotion_id UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    PRIMARY KEY (coupon_id, promotion_id)
);

CREATE TABLE customer_coupon (            -- targeted/loyalty assignment (customercoupon analog)
    customer_id UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    coupon_id   UUID NOT NULL REFERENCES coupon(id) ON DELETE CASCADE,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    notified    BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (customer_id, coupon_id)
);

CREATE TABLE coupon_redemption (          -- written on order placement, deleted on cancellation
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coupon_id   UUID NOT NULL REFERENCES coupon(id),
    coupon_code VARCHAR(120) NOT NULL,               -- the concrete (possibly generated) code used
    order_id    UUID NOT NULL,                       -- FK added post-hoc
    customer_id UUID REFERENCES customer(id),
    redeemed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_redemption_code ON coupon_redemption (coupon_code);
CREATE INDEX idx_redemption_coupon_customer ON coupon_redemption (coupon_id, customer_id);

-- ============================================================================
-- 8. CART, ORDER & FULFILMENT CONTEXT
--    (SAP patterns kept: cart-calculation pipeline persists results on the
--     cart; checkout steps mutate the cart; order = immutable snapshot incl.
--     denormalized address copies; durable event-resumed fulfilment saga
--     (Process Engine -> persisted state machine + event inbox);
--     consignment sub-flow; returns first-class.
--     Guest checkout: nullable customer + secure lookup token.
--     B2B reserved: AWAITING_APPROVAL status slot, organization_id.)
-- ============================================================================

CREATE TABLE delivery_mode (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,        -- 'standard','express','store-pickup'
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE delivery_mode_translation (
    delivery_mode_id UUID NOT NULL REFERENCES delivery_mode(id) ON DELETE CASCADE,
    locale           VARCHAR(20) NOT NULL REFERENCES locale(code),
    name             VARCHAR(120) NOT NULL,
    description      VARCHAR(400),
    PRIMARY KEY (delivery_mode_id, locale)
);

CREATE TABLE delivery_cost (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    delivery_mode_id UUID NOT NULL REFERENCES delivery_mode(id) ON DELETE CASCADE,
    store_id         UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    currency         VARCHAR(3) NOT NULL REFERENCES currency(code),
    min_order_value  NUMERIC(19,4) NOT NULL DEFAULT 0,   -- threshold ladder (free above X)
    cost             NUMERIC(19,4) NOT NULL,
    UNIQUE (delivery_mode_id, store_id, currency, min_order_value)
);

CREATE TABLE cart (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id            UUID NOT NULL REFERENCES store(id),
    customer_id         UUID REFERENCES customer(id) ON DELETE SET NULL,
    guest_token         VARCHAR(64) UNIQUE,               -- anonymous-cart lookup (guid pattern)
    currency            VARCHAR(3) NOT NULL REFERENCES currency(code),
    locale              VARCHAR(20) NOT NULL REFERENCES locale(code),
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','MERGED','ABANDONED','ORDERED')),
    delivery_address_id UUID REFERENCES address(id) ON DELETE SET NULL,
    billing_address_id  UUID REFERENCES address(id) ON DELETE SET NULL,
    delivery_mode_id    UUID REFERENCES delivery_mode(id),
    subtotal            NUMERIC(19,4) NOT NULL DEFAULT 0,
    discount_total      NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_total           NUMERIC(19,4) NOT NULL DEFAULT 0,
    delivery_cost       NUMERIC(19,4) NOT NULL DEFAULT 0,
    grand_total         NUMERIC(19,4) NOT NULL DEFAULT 0,
    calculated          BOOLEAN NOT NULL DEFAULT FALSE,
    last_calculated_at  TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version         BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_cart_customer ON cart (customer_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_cart_abandoned ON cart (updated_at) WHERE status = 'ACTIVE';

CREATE TABLE cart_entry (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cart_id         UUID NOT NULL REFERENCES cart(id) ON DELETE CASCADE,
    variant_id      UUID NOT NULL REFERENCES product_variant(id),
    quantity        INT NOT NULL CHECK (quantity > 0),
    base_unit_price NUMERIC(19,4) NOT NULL DEFAULT 0,
    discount_amount NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_amount      NUMERIC(19,4) NOT NULL DEFAULT 0,
    line_total      NUMERIC(19,4) NOT NULL DEFAULT 0,
    is_gift         BOOLEAN NOT NULL DEFAULT FALSE,       -- free-gift promotion line
    position        INT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version     BIGINT NOT NULL DEFAULT 0,
    UNIQUE (cart_id, variant_id, is_gift)
);

CREATE TABLE cart_coupon (                -- normalized applied codes (never a string collection)
    cart_id     UUID NOT NULL REFERENCES cart(id) ON DELETE CASCADE,
    coupon_id   UUID NOT NULL REFERENCES coupon(id),
    coupon_code VARCHAR(120) NOT NULL,
    applied_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (cart_id, coupon_code)
);

CREATE TABLE customer_order (             -- "order" is reserved-ish; explicit name
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number         VARCHAR(30) NOT NULL UNIQUE,     -- human-readable, per-store sequence
    store_id             UUID NOT NULL REFERENCES store(id),
    customer_id          UUID REFERENCES customer(id),
    organization_id      UUID REFERENCES organization(id),  -- B2B reserved
    guest_email          VARCHAR(254),
    guest_lookup_token   VARCHAR(64) UNIQUE,              -- secure guest order lookup
    currency             VARCHAR(3) NOT NULL REFERENCES currency(code),
    locale               VARCHAR(20) NOT NULL REFERENCES locale(code),
    status               VARCHAR(30) NOT NULL DEFAULT 'PLACED'
        CHECK (status IN ('PLACED','AWAITING_PAYMENT','PAYMENT_FAILED','AWAITING_APPROVAL',
                          'CONFIRMED','IN_FULFILMENT','PARTIALLY_SHIPPED','SHIPPED',
                          'DELIVERED','COMPLETED','CANCELLED')),
    payment_status       VARCHAR(30) NOT NULL DEFAULT 'PENDING'
        CHECK (payment_status IN ('PENDING','AUTHORIZED','PAID','PARTIALLY_REFUNDED','REFUNDED','FAILED')),
    -- order-time immutable address snapshots (denormalized copies, not FKs):
    ship_recipient_name  VARCHAR(160) NOT NULL,
    ship_phone           VARCHAR(20) NOT NULL,
    ship_line1           VARCHAR(200) NOT NULL,
    ship_line2           VARCHAR(200),
    ship_city            VARCHAR(80) NOT NULL,
    ship_state           VARCHAR(80) NOT NULL,
    ship_postal_code     VARCHAR(10) NOT NULL,
    ship_country         VARCHAR(2) NOT NULL DEFAULT 'IN',
    bill_recipient_name  VARCHAR(160),
    bill_line1           VARCHAR(200),
    bill_line2           VARCHAR(200),
    bill_city            VARCHAR(80),
    bill_state           VARCHAR(80),
    bill_postal_code     VARCHAR(10),
    bill_country         VARCHAR(2),
    delivery_mode_code   VARCHAR(60) NOT NULL,            -- snapshot, not FK
    -- fulfilment channel: DELIVERY ships to the address above;
    -- PICKUP is collected at pickup_warehouse_id (a RETAIL_STORE warehouse)
    fulfilment_type      VARCHAR(20) NOT NULL DEFAULT 'DELIVERY'
        CHECK (fulfilment_type IN ('DELIVERY','PICKUP')),
    pickup_warehouse_id  UUID REFERENCES warehouse(id),
    pickup_contact_name  VARCHAR(160),                    -- collector may differ from buyer
    pickup_contact_phone VARCHAR(20),
    CHECK (fulfilment_type <> 'PICKUP' OR pickup_warehouse_id IS NOT NULL),
    subtotal             NUMERIC(19,4) NOT NULL,
    discount_total       NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_total            NUMERIC(19,4) NOT NULL DEFAULT 0,
    delivery_cost        NUMERIC(19,4) NOT NULL DEFAULT 0,
    grand_total          NUMERIC(19,4) NOT NULL,
    source_cart_id       UUID REFERENCES cart(id) ON DELETE SET NULL,
    placed_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version          BIGINT NOT NULL DEFAULT 0,
    CHECK (customer_id IS NOT NULL OR guest_email IS NOT NULL)
);
CREATE INDEX idx_order_customer ON customer_order (customer_id, placed_at DESC);
CREATE INDEX idx_order_store_status ON customer_order (store_id, status);

CREATE TABLE order_entry (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id        UUID NOT NULL REFERENCES customer_order(id) ON DELETE CASCADE,
    variant_id      UUID REFERENCES product_variant(id),  -- nullable: product may be deleted later
    -- immutable snapshots:
    sku             VARCHAR(80) NOT NULL,
    product_name    VARCHAR(255) NOT NULL,
    variant_summary VARCHAR(255),                          -- 'Size: M / Color: Red'
    quantity        INT NOT NULL CHECK (quantity > 0),
    base_unit_price NUMERIC(19,4) NOT NULL,
    discount_amount NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_amount      NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_rate        NUMERIC(7,4),
    hsn_code        VARCHAR(10),                           -- GST invoice line requirement
    line_total      NUMERIC(19,4) NOT NULL,
    is_gift         BOOLEAN NOT NULL DEFAULT FALSE,
    position        INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_order_entry_order ON order_entry (order_id);

CREATE TABLE order_coupon (               -- snapshot of codes applied at placement
    order_id    UUID NOT NULL REFERENCES customer_order(id) ON DELETE CASCADE,
    coupon_id   UUID NOT NULL REFERENCES coupon(id),
    coupon_code VARCHAR(120) NOT NULL,
    PRIMARY KEY (order_id, coupon_code)
);

CREATE TABLE order_status_history (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id    UUID NOT NULL REFERENCES customer_order(id) ON DELETE CASCADE,
    from_status VARCHAR(30),
    to_status   VARCHAR(30) NOT NULL,
    changed_by  VARCHAR(120),                              -- 'system' | user id | agent id
    note        VARCHAR(500),
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_status_history_order ON order_status_history (order_id, changed_at);

-- ---- Durable fulfilment saga (replaces hybris Process Engine) -------------
CREATE TABLE fulfilment_process (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id      UUID NOT NULL REFERENCES customer_order(id) ON DELETE CASCADE,
    process_code  VARCHAR(60) NOT NULL,                    -- which process variant (per-store selectable)
    current_state VARCHAR(60) NOT NULL,
    state_data    JSONB NOT NULL DEFAULT '{}',             -- saga context (genuinely dynamic)
    status        VARCHAR(20) NOT NULL DEFAULT 'RUNNING'
        CHECK (status IN ('RUNNING','WAITING','COMPLETED','FAILED','CANCELLED')),
    started_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version   BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_process_order ON fulfilment_process (order_id);
CREATE INDEX idx_process_waiting ON fulfilment_process (status, current_state) WHERE status = 'WAITING';

CREATE TABLE process_event_inbox (        -- the <wait><event> analog: named events resume the saga
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    process_id   UUID NOT NULL REFERENCES fulfilment_process(id) ON DELETE CASCADE,
    event_name   VARCHAR(120) NOT NULL,
    payload      JSONB NOT NULL DEFAULT '{}',
    received_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    consumed_at  TIMESTAMPTZ,
    UNIQUE (process_id, event_name, received_at)
);

CREATE TABLE consignment (                -- one shipment (single-warehouse default; splitting supported)
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id       UUID NOT NULL REFERENCES customer_order(id) ON DELETE CASCADE,
    code           VARCHAR(40) NOT NULL UNIQUE,
    warehouse_id   UUID REFERENCES warehouse(id),
    -- READY_FOR_PICKUP / PICKED_UP are the BOPIS terminal path; a pickup
    -- consignment skips SHIPPED/IN_TRANSIT entirely
    status         VARCHAR(30) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','SENT_TO_WAREHOUSE','PICKED','PACKED',
                          'SHIPPED','IN_TRANSIT','DELIVERED',
                          'READY_FOR_PICKUP','PICKED_UP','CANCELLED')),
    carrier        VARCHAR(80),                            -- Delhivery/Shiprocket/BlueDart...
    tracking_id    VARCHAR(120),
    shipped_at     TIMESTAMPTZ,
    delivered_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version    BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_consignment_order ON consignment (order_id);

CREATE TABLE consignment_entry (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    consignment_id UUID NOT NULL REFERENCES consignment(id) ON DELETE CASCADE,
    order_entry_id UUID NOT NULL REFERENCES order_entry(id),
    quantity       INT NOT NULL CHECK (quantity > 0)
);

-- first-class flow: 25-40% return rates are normal in Indian fashion (spike B).
-- Refund is issued on QC_PASSED, never on receipt (spike B-4/B-5).
CREATE TABLE return_request (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id            UUID NOT NULL REFERENCES customer_order(id),
    code                VARCHAR(40) NOT NULL UNIQUE,
    status              VARCHAR(30) NOT NULL DEFAULT 'REQUESTED'
        CHECK (status IN ('REQUESTED','APPROVED','PICKUP_SCHEDULED','IN_TRANSIT',
                          'RECEIVED','QC_PASSED','QC_FAILED','REFUNDED','REJECTED','CANCELLED')),
    reason              VARCHAR(60) NOT NULL,              -- SIZE_ISSUE, DAMAGED, NOT_AS_DESCRIBED...
    comment             VARCHAR(1000),
    -- eligibility basis (spike B-1): window runs from delivery, not placement
    order_delivered_at  TIMESTAMPTZ,
    -- reverse logistics (spike B-10): single package, no consignment entity needed
    pickup_carrier      VARCHAR(80),
    pickup_tracking_id  VARCHAR(120),
    pickup_scheduled_at TIMESTAMPTZ,
    received_at         TIMESTAMPTZ,
    -- QC gate (spike B-4)
    qc_outcome_note     VARCHAR(500),
    qc_by               VARCHAR(120),
    qc_at               TIMESTAMPTZ,
    -- refund traceability (spike B-11); FK deferred: payment tables are defined later
    refund_entry_id     UUID,
    refund_total        NUMERIC(19,4),
    refunded_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version         BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_return_order ON return_request (order_id);
CREATE INDEX idx_return_status ON return_request (status);

-- line-level with quantity: partial returns are the default case (spike B-2).
-- refund_amount is computed by re-evaluating promotions over RETAINED lines (spike B4),
-- using promotion_consumed_entry as the starting point.
CREATE TABLE return_entry (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    return_request_id UUID NOT NULL REFERENCES return_request(id) ON DELETE CASCADE,
    order_entry_id    UUID NOT NULL REFERENCES order_entry(id),
    quantity          INT NOT NULL CHECK (quantity > 0),
    refund_amount     NUMERIC(19,4),
    restocked         BOOLEAN NOT NULL DEFAULT FALSE       -- true once stock_movement written
);

-- deferred FKs from promotion/coupon context into orders:
ALTER TABLE promotion_result ADD CONSTRAINT fk_promo_result_order
    FOREIGN KEY (order_id) REFERENCES customer_order(id) ON DELETE CASCADE;
ALTER TABLE promotion_applied_action ADD CONSTRAINT fk_promo_action_entry
    FOREIGN KEY (order_entry_id) REFERENCES order_entry(id) ON DELETE SET NULL;
ALTER TABLE promotion_consumed_entry ADD CONSTRAINT fk_promo_consumed_entry
    FOREIGN KEY (order_entry_id) REFERENCES order_entry(id) ON DELETE CASCADE;
ALTER TABLE coupon_redemption ADD CONSTRAINT fk_redemption_order
    FOREIGN KEY (order_id) REFERENCES customer_order(id) ON DELETE CASCADE;

-- ============================================================================
-- 9. PAYMENT CONTEXT
--    (SAP patterns kept: append-only transaction/entry ledger, normalized
--     3-value outcome, per-entry idempotency key, JSONB gateway property bag,
--     webhook dedup-by-unique-constraint)
-- ============================================================================

CREATE TABLE payment_instrument (         -- tokenized saved method (PCI: tokens only, RBI-compliant)
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id   UUID REFERENCES customer(id) ON DELETE CASCADE,
    gateway       VARCHAR(40) NOT NULL,             -- 'RAZORPAY','PAYU',...
    method_type   VARCHAR(20) NOT NULL
        CHECK (method_type IN ('CARD','UPI','WALLET','NETBANKING','COD','GIFT_CARD','BNPL')),
    gateway_token VARCHAR(200),                     -- gateway-vault token, never PAN/VPA in clear
    masked_detail VARCHAR(60),                      -- '**** 4242', 'user@upi'
    expires_at    DATE,
    is_default    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version   BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_instrument_customer ON payment_instrument (customer_id);

CREATE TABLE payment_transaction (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id         UUID NOT NULL REFERENCES customer_order(id),
    gateway          VARCHAR(40) NOT NULL,
    instrument_id    UUID REFERENCES payment_instrument(id),
    method_type      VARCHAR(20) NOT NULL,
    currency         VARCHAR(3) NOT NULL REFERENCES currency(code),
    requested_amount NUMERIC(19,4) NOT NULL,
    status           VARCHAR(30) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','AUTHORIZED','CAPTURED','PARTIALLY_REFUNDED',
                          'REFUNDED','FAILED','VOIDED','EXPIRED')),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version      BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_payment_txn_order ON payment_transaction (order_id);

CREATE TABLE payment_transaction_entry (  -- APPEND-ONLY ledger; never UPDATE rows here
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_id    UUID NOT NULL REFERENCES payment_transaction(id) ON DELETE CASCADE,
    entry_type        VARCHAR(20) NOT NULL
        CHECK (entry_type IN ('AUTHORIZATION','CAPTURE','SALE','REFUND','VOID','STATUS_CHECK')),
    amount            NUMERIC(19,4) NOT NULL,
    outcome           VARCHAR(10) NOT NULL
        CHECK (outcome IN ('ACCEPT','REVIEW','DECLINE','ERROR')),
    request_id        VARCHAR(120) NOT NULL,        -- idempotency key sent to gateway
    gateway_reference VARCHAR(200),                 -- gateway's transaction/payment id
    properties        JSONB NOT NULL DEFAULT '{}',  -- gateway-specific fields (escape hatch)
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (transaction_id, request_id)
);

CREATE TABLE webhook_event (              -- land-then-process + dedup-by-unique-constraint
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source       VARCHAR(60) NOT NULL,              -- 'razorpay','delhivery',...
    event_key    VARCHAR(200) NOT NULL,             -- provider event id (dedup key)
    event_type   VARCHAR(120),
    payload      JSONB NOT NULL,
    received_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    processed_at TIMESTAMPTZ,
    status       VARCHAR(20) NOT NULL DEFAULT 'RECEIVED'
        CHECK (status IN ('RECEIVED','PROCESSED','FAILED','IGNORED')),
    UNIQUE (source, event_key)
);
CREATE INDEX idx_webhook_pending ON webhook_event (status, received_at) WHERE status = 'RECEIVED';

-- ============================================================================
-- 10. CMS / CONTENT CONTEXT
--     (SAP patterns kept: page->slot->component; page types bound to catalog
--      objects, resolved contextually; flex components with JSONB payload;
--      audience restrictions; draft->published lifecycle + preview)
-- ============================================================================

CREATE TABLE page_template (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,        -- 'product-detail','landing'
    name        VARCHAR(160) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE template_slot (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id UUID NOT NULL REFERENCES page_template(id) ON DELETE CASCADE,
    slot_code   VARCHAR(80) NOT NULL,               -- 'hero','below-grid'
    position    INT NOT NULL DEFAULT 0,
    allowed_component_types TEXT[],                 -- NULL = any
    UNIQUE (template_id, slot_code)
);

CREATE TABLE cms_page (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    template_id  UUID NOT NULL REFERENCES page_template(id),
    code         VARCHAR(120) NOT NULL,             -- slug or logical id
    page_type    VARCHAR(20) NOT NULL DEFAULT 'CONTENT'
        CHECK (page_type IN ('CONTENT','PRODUCT','CATEGORY','LANDING','HOME')),
    -- contextual binding (PRODUCT/CATEGORY pages resolve by object, not URL):
    bound_category_id UUID REFERENCES category(id) ON DELETE CASCADE,
    status       VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','PENDING_APPROVAL','PUBLISHED','ARCHIVED')),
    published_at TIMESTAMPTZ,
    valid_from   TIMESTAMPTZ,
    valid_to     TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version  BIGINT NOT NULL DEFAULT 0,
    UNIQUE (store_id, code)
);

CREATE TABLE cms_page_translation (
    page_id     UUID NOT NULL REFERENCES cms_page(id) ON DELETE CASCADE,
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    title       VARCHAR(200) NOT NULL,
    seo_title   VARCHAR(200),
    seo_description VARCHAR(400),
    PRIMARY KEY (page_id, locale)
);

CREATE TABLE cms_component (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    component_type VARCHAR(80) NOT NULL,            -- 'banner','product-carousel','paragraph','flex'
    name         VARCHAR(160) NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED')),
    config       JSONB NOT NULL DEFAULT '{}',       -- non-localized settings (flexType payload)
    valid_from   TIMESTAMPTZ,
    valid_to     TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version  BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE cms_component_translation (
    component_id UUID NOT NULL REFERENCES cms_component(id) ON DELETE CASCADE,
    locale       VARCHAR(20) NOT NULL REFERENCES locale(code),
    content      JSONB NOT NULL DEFAULT '{}',       -- localized text/media refs per component schema
    PRIMARY KEY (component_id, locale)
);

CREATE TABLE page_slot_component (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    page_id      UUID NOT NULL REFERENCES cms_page(id) ON DELETE CASCADE,
    slot_code    VARCHAR(80) NOT NULL,
    component_id UUID NOT NULL REFERENCES cms_component(id) ON DELETE CASCADE,
    position     INT NOT NULL DEFAULT 0,
    UNIQUE (page_id, slot_code, component_id)
);

CREATE TABLE cms_restriction (            -- audience targeting on pages/components
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    page_id      UUID REFERENCES cms_page(id) ON DELETE CASCADE,
    component_id UUID REFERENCES cms_component(id) ON DELETE CASCADE,
    restriction_type VARCHAR(30) NOT NULL
        CHECK (restriction_type IN ('CUSTOMER_SEGMENT','CATEGORY','PRODUCT','TIME','CAMPAIGN')),
    positive     BOOLEAN NOT NULL DEFAULT TRUE,     -- show-if vs hide-if
    config       JSONB NOT NULL DEFAULT '{}',       -- segment ids / date window / campaign code
    CHECK (num_nonnulls(page_id, component_id) = 1)
);

CREATE TABLE navigation_node (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id    UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    parent_id   UUID REFERENCES navigation_node(id) ON DELETE CASCADE,
    position    INT NOT NULL DEFAULT 0,
    link_type   VARCHAR(20) NOT NULL DEFAULT 'CATEGORY'
        CHECK (link_type IN ('CATEGORY','PAGE','URL','NONE')),
    category_id UUID REFERENCES category(id) ON DELETE CASCADE,
    page_id     UUID REFERENCES cms_page(id) ON DELETE CASCADE,
    external_url VARCHAR(500),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE navigation_node_translation (
    node_id UUID NOT NULL REFERENCES navigation_node(id) ON DELETE CASCADE,
    locale  VARCHAR(20) NOT NULL REFERENCES locale(code),
    title   VARCHAR(120) NOT NULL,
    PRIMARY KEY (node_id, locale)
);

-- ============================================================================
-- 11. i18n LABEL STORE
--     (DB-backed, cache-invalidated UI copy — editable without redeploy)
-- ============================================================================

CREATE TABLE localized_label (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    label_key   VARCHAR(200) NOT NULL,
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    store_id    UUID REFERENCES store(id) ON DELETE CASCADE,  -- NULL = platform-wide
    scope       VARCHAR(20) NOT NULL DEFAULT 'STOREFRONT'
        CHECK (scope IN ('STOREFRONT','ADMIN')),
    value       TEXT NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by  VARCHAR(120),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uq_label_key_locale_store
    ON localized_label (label_key, locale, COALESCE(store_id, '00000000-0000-0000-0000-000000000000'::uuid), scope);

-- ============================================================================
-- 12. SEARCH CONFIG (business-editable pieces; index mappings live in code)
-- ============================================================================

CREATE TABLE search_synonym (
    id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id UUID REFERENCES store(id) ON DELETE CASCADE,
    locale   VARCHAR(20) NOT NULL REFERENCES locale(code),
    terms    TEXT[] NOT NULL,                        -- ['kurta','kurti'] bidirectional group
    active   BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE keyword_redirect (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id   UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    locale     VARCHAR(20) NOT NULL REFERENCES locale(code),
    keyword    VARCHAR(120) NOT NULL,
    match_type VARCHAR(20) NOT NULL DEFAULT 'EXACT'
        CHECK (match_type IN ('EXACT','CONTAINS','STARTS_WITH')),
    target_url VARCHAR(500) NOT NULL,
    active     BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE search_boost_rule (          -- adaptive-search-style merchandising (phase 2 UI)
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id    UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    category_id UUID REFERENCES category(id) ON DELETE CASCADE,   -- NULL = global
    query_text  VARCHAR(200),                                      -- NULL = category browse
    rule_type   VARCHAR(10) NOT NULL CHECK (rule_type IN ('BOOST','BURY','PIN')),
    product_id  UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    weight      NUMERIC(8,2),
    pin_position INT,
    valid_from  TIMESTAMPTZ,
    valid_to    TIMESTAMPTZ,
    active      BOOLEAN NOT NULL DEFAULT TRUE
);

-- ============================================================================
-- 13. CUSTOMER SERVICE & AGENT (ASM) CONTEXT
--     (impersonation is session-state, not persisted — only the AUDIT is)
-- ============================================================================

CREATE TABLE support_ticket (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(30) NOT NULL UNIQUE,
    customer_id UUID REFERENCES customer(id),
    order_id    UUID REFERENCES customer_order(id),
    store_id    UUID REFERENCES store(id),
    status      VARCHAR(20) NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN','IN_PROGRESS','WAITING_CUSTOMER','RESOLVED','CLOSED')),
    priority    VARCHAR(10) NOT NULL DEFAULT 'MEDIUM'
        CHECK (priority IN ('LOW','MEDIUM','HIGH','URGENT')),
    subject     VARCHAR(255) NOT NULL,
    assigned_to VARCHAR(120),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_ticket_customer ON support_ticket (customer_id);

CREATE TABLE ticket_message (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id   UUID NOT NULL REFERENCES support_ticket(id) ON DELETE CASCADE,
    author_type VARCHAR(10) NOT NULL CHECK (author_type IN ('CUSTOMER','AGENT','SYSTEM')),
    author_ref  VARCHAR(120),
    body        TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE agent_activity_log (         -- impersonation audit: who really did what
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    agent_id    VARCHAR(120) NOT NULL,               -- admin-identity subject
    customer_id UUID REFERENCES customer(id) ON DELETE SET NULL,
    action      VARCHAR(60) NOT NULL,                -- 'EMULATION_START','CART_BIND','ORDER_PLACED_ON_BEHALF'...
    cart_id     UUID,
    order_id    UUID,
    detail      JSONB NOT NULL DEFAULT '{}',
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_agent_log_agent ON agent_activity_log (agent_id, occurred_at DESC);
CREATE INDEX idx_agent_log_customer ON agent_activity_log (customer_id);

-- ============================================================================
-- 13b. REVIEWS & RATINGS
--      Matches the OCC contract found in the Spartacus source
--      (products/{code}/reviews + averageRating + numberOfReviews).
--      Moderation is mandatory, not optional: this is public UGC.
-- ============================================================================

CREATE TABLE product_review (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id        UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    variant_id        UUID REFERENCES product_variant(id) ON DELETE SET NULL,  -- "reviewed size M"
    store_id          UUID REFERENCES store(id),
    customer_id       UUID REFERENCES customer(id) ON DELETE SET NULL,
    author_name       VARCHAR(120),                  -- display name snapshot
    rating            SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    title             VARCHAR(200),
    body              TEXT,
    locale            VARCHAR(20) REFERENCES locale(code),
    -- trust signals
    verified_purchase BOOLEAN NOT NULL DEFAULT FALSE,
    order_id          UUID,                          -- FK deferred (orders defined earlier, kept nullable)
    fit_feedback      VARCHAR(20)                    -- fashion-specific: sizing signal
        CHECK (fit_feedback IN ('RUNS_SMALL','TRUE_TO_SIZE','RUNS_LARGE')),
    -- moderation
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','APPROVED','REJECTED','FLAGGED')),
    moderated_by      VARCHAR(120),
    moderated_at      TIMESTAMPTZ,
    moderation_note   VARCHAR(500),
    helpful_count     INT NOT NULL DEFAULT 0,
    reported_count    INT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version       BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_review_product ON product_review (product_id, status);
CREATE INDEX idx_review_customer ON product_review (customer_id);
CREATE INDEX idx_review_moderation ON product_review (status, created_at) WHERE status = 'PENDING';
-- one review per customer per product
CREATE UNIQUE INDEX uq_review_customer_product
    ON product_review (customer_id, product_id) WHERE customer_id IS NOT NULL;

-- photo reviews are near-universal in Indian fashion
CREATE TABLE review_media (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    review_id UUID NOT NULL REFERENCES product_review(id) ON DELETE CASCADE,
    media_id  UUID NOT NULL REFERENCES media(id),
    position  INT NOT NULL DEFAULT 0
);

CREATE TABLE review_vote (
    review_id   UUID NOT NULL REFERENCES product_review(id) ON DELETE CASCADE,
    customer_id UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    vote        VARCHAR(12) NOT NULL CHECK (vote IN ('HELPFUL','NOT_HELPFUL')),
    voted_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (review_id, customer_id)
);

-- ============================================================================
-- 13c. NOTIFICATIONS
--      WhatsApp is effectively mandatory for Indian commerce; per-channel
--      consent is a DPDP Act requirement, not a nicety.
-- ============================================================================

CREATE TABLE notification_template (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL,               -- 'ORDER_CONFIRMED', 'BACK_IN_STOCK'
    channel     VARCHAR(20) NOT NULL
        CHECK (channel IN ('EMAIL','SMS','WHATSAPP','PUSH')),
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    store_id    UUID REFERENCES store(id) ON DELETE CASCADE,   -- NULL = platform default
    subject     VARCHAR(300),
    body        TEXT NOT NULL,
    provider_template_ref VARCHAR(200),             -- WhatsApp/SMS pre-approved template id
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uq_notification_template
    ON notification_template (code, channel, locale,
        COALESCE(store_id, '00000000-0000-0000-0000-000000000000'::uuid));

CREATE TABLE notification_preference (
    customer_id UUID NOT NULL REFERENCES customer(id) ON DELETE CASCADE,
    channel     VARCHAR(20) NOT NULL
        CHECK (channel IN ('EMAIL','SMS','WHATSAPP','PUSH')),
    category    VARCHAR(30) NOT NULL
        CHECK (category IN ('TRANSACTIONAL','MARKETING','BACK_IN_STOCK','PRICE_DROP','REVIEW_REQUEST')),
    opted_in    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (customer_id, channel, category)
);

CREATE TABLE notification_log (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     UUID REFERENCES customer(id) ON DELETE SET NULL,
    recipient       VARCHAR(254) NOT NULL,          -- email / phone at send time
    channel         VARCHAR(20) NOT NULL,
    template_code   VARCHAR(80) NOT NULL,
    reference_type  VARCHAR(30),                    -- ORDER | RETURN | PRODUCT
    reference_id    UUID,
    status          VARCHAR(20) NOT NULL DEFAULT 'QUEUED'
        CHECK (status IN ('QUEUED','SENT','DELIVERED','READ','FAILED','BOUNCED','SUPPRESSED')),
    provider_message_id VARCHAR(200),
    error           VARCHAR(500),
    sent_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notification_customer ON notification_log (customer_id, created_at DESC);
CREATE INDEX idx_notification_pending ON notification_log (status, created_at) WHERE status = 'QUEUED';

-- back-in-stock: a core fashion flow (size sells out, shopper waits).
-- Pairs with the OOTB stocknotification capability seen in the source.
CREATE TABLE back_in_stock_subscription (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    variant_id   UUID NOT NULL REFERENCES product_variant(id) ON DELETE CASCADE,
    customer_id  UUID REFERENCES customer(id) ON DELETE CASCADE,
    contact      VARCHAR(254) NOT NULL,             -- supports guests
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    channel      VARCHAR(20) NOT NULL DEFAULT 'EMAIL'
        CHECK (channel IN ('EMAIL','SMS','WHATSAPP','PUSH')),
    status       VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','NOTIFIED','EXPIRED','CANCELLED')),
    notified_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (variant_id, contact, store_id)
);
CREATE INDEX idx_bis_variant ON back_in_stock_subscription (variant_id) WHERE status = 'ACTIVE';

-- ============================================================================
-- 14. OUTBOX (transactional event publishing to Kafka — designed from scratch,
--     since the source platform has no broker; replaces outboundsync/deltadetection)
-- ============================================================================

CREATE TABLE event_outbox (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(60) NOT NULL,             -- 'ORDER','PRODUCT','STOCK'...
    aggregate_id   UUID NOT NULL,
    event_type     VARCHAR(120) NOT NULL,            -- 'order.placed','payment.capture.succeeded'
    payload        JSONB NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished ON event_outbox (created_at) WHERE published_at IS NULL;

-- ============================================================================
-- 15. COVERAGE-AUDIT ADDITIONS
--     (gaps found by tracing every deployment table in the source items.xml
--      files — catalog, core, europe1, promotions, promotionengineservices,
--      ruleengine, ruleengineservices, voucher — against this schema;
--      see migration-phase4-coverage-audit.md for the full matrix)
-- ============================================================================

-- Cat2MedRel (145) + Category.thumbnail/picture: category imagery for
-- navigation tiles, banners, PLP headers — core fashion storefront need
CREATE TABLE category_media (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES category(id) ON DELETE CASCADE,
    media_id    UUID NOT NULL REFERENCES media(id),
    usage       VARCHAR(20) NOT NULL DEFAULT 'BANNER'
        CHECK (usage IN ('BANNER','THUMBNAIL','ICON')),
    position    INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_category_media_category ON category_media (category_id);

-- Keywords (602) + Prod2KeywordRel (604): per-locale merchandising search
-- terms per product ('kurti' for a kurta listing) — feeds the search index
CREATE TABLE product_search_keyword (
    product_id UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    locale     VARCHAR(20) NOT NULL REFERENCES locale(code),
    keyword    VARCHAR(120) NOT NULL,
    position   INT NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id, locale, keyword)
);

-- SapUserVerifiTokens (62): hashed one-time verification tokens — OTP-first
-- login/registration is the norm for Indian B2C; token stored hashed only,
-- with attempt counter and expiry (mirrors the SAP shape)
CREATE TABLE verification_token (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    identifier      VARCHAR(254) NOT NULL,          -- email or phone the OTP was sent to
    customer_id     UUID REFERENCES customer(id) ON DELETE CASCADE,  -- NULL pre-registration
    purpose         VARCHAR(30) NOT NULL
        CHECK (purpose IN ('LOGIN','REGISTRATION','PASSWORD_RESET','GUEST_ORDER_ACCESS')),
    token_hash      VARCHAR(200) NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    failed_attempts INT NOT NULL DEFAULT 0,
    consumed_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_verification_identifier ON verification_token (identifier, purpose);
CREATE INDEX idx_verification_expiry ON verification_token (expires_at);

-- Campaign2SourceRuleRel (5310): campaign as a first-class entity — also
-- closes the dangling CAMPAIGN reference in cms_restriction
CREATE TABLE campaign (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) NOT NULL UNIQUE,
    name        VARCHAR(200) NOT NULL,
    start_at    TIMESTAMPTZ,
    end_at      TIMESTAMPTZ,
    active      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE promotion_campaign (
    promotion_id UUID NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    campaign_id  UUID NOT NULL REFERENCES campaign(id) ON DELETE CASCADE,
    PRIMARY KEY (promotion_id, campaign_id)
);

-- ============================================================================
-- 16. DEFERRED CIRCULAR FKs
-- ============================================================================

ALTER TABLE customer ADD CONSTRAINT fk_customer_default_ship
    FOREIGN KEY (default_shipping_address_id) REFERENCES address(id) ON DELETE SET NULL;
ALTER TABLE customer ADD CONSTRAINT fk_customer_default_bill
    FOREIGN KEY (default_billing_address_id) REFERENCES address(id) ON DELETE SET NULL;

-- spike B-11: return -> the payment ledger entry that actually issued the refund
-- (deferred because payment_transaction_entry is defined after return_request)
ALTER TABLE return_request ADD CONSTRAINT fk_return_refund_entry
    FOREIGN KEY (refund_entry_id) REFERENCES payment_transaction_entry(id);

-- V2: collection hero image (media defined after collection)
ALTER TABLE collection ADD CONSTRAINT fk_collection_hero_media
    FOREIGN KEY (hero_media_id) REFERENCES media(id);

-- V2: verified-purchase review -> the order that proves it
ALTER TABLE product_review ADD CONSTRAINT fk_review_order
    FOREIGN KEY (order_id) REFERENCES customer_order(id) ON DELETE SET NULL;

-- ============================================================================
-- END V1
-- ============================================================================
