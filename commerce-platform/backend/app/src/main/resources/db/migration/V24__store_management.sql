-- ============================================================================
-- V24 — Store Management, phase 1: Website, StoreLocation, StoreChannel.
--
-- "Website" (a customer-facing storefront belonging to a Store) has never
-- existed in this schema — Store alone covered both the commerce operating
-- context and its one implicit storefront. This migration adds it as its own
-- table rather than widening Store further, so a Store can eventually carry
-- more than one Website without another rename-in-place.
--
-- Deliberately NOT modeled here (each gets its own migration when its own
-- phase lands, not a stub today): promotion assignment, content/search/SEO
-- configuration beyond the two SEO scalar fields below, and a typed
-- Store/Website "configuration" object. "StoreCatalog" from the original
-- spec is also deliberately absent — this codebase has one shared catalog
-- with per-store visibility (product_store), not N named catalogs per store
-- (see V19's own note on the same point for Store); a Website's catalog
-- visibility reuses that existing mechanism rather than inventing a Catalog
-- entity the rest of the codebase doesn't have.
-- ============================================================================

CREATE TABLE website (
    id                             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id                       UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    code                           VARCHAR(60) NOT NULL UNIQUE,
    name                           VARCHAR(120) NOT NULL,
    status                         VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                                       CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED')),
    website_type                   VARCHAR(40),
    domain                         VARCHAR(255) NOT NULL UNIQUE,
    base_url                       VARCHAR(500) NOT NULL,
    secure_url                     VARCHAR(500),
    default_locale                 VARCHAR(20) NOT NULL REFERENCES locale(code),
    default_currency               VARCHAR(3) NOT NULL REFERENCES currency(code),
    country                        VARCHAR(2) NOT NULL,
    region                         VARCHAR(80),
    timezone                       VARCHAR(40) NOT NULL DEFAULT 'Asia/Kolkata',
    contact_email                  VARCHAR(255),
    contact_phone                  VARCHAR(30),
    -- References media_asset directly rather than duplicating a "logo" concept:
    -- a website's logo is a media asset like any other, managed through the
    -- existing Media Library.
    logo_media_id                  UUID REFERENCES media_asset(id),
    favicon_media_id               UUID REFERENCES media_asset(id),
    seo_title                      VARCHAR(255),
    seo_description                VARCHAR(500),
    checkout_enabled                BOOLEAN NOT NULL DEFAULT TRUE,
    guest_checkout_enabled          BOOLEAN NOT NULL DEFAULT TRUE,
    customer_registration_enabled   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at                      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version                     BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_website_store ON website(store_id);

-- Mirrors store_locale/store_currency exactly, one level down.
CREATE TABLE website_language (
    website_id  UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    locale      VARCHAR(20) NOT NULL REFERENCES locale(code),
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    is_default  BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (website_id, locale)
);

CREATE TABLE website_currency (
    website_id  UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    currency    VARCHAR(3) NOT NULL REFERENCES currency(code),
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    is_default  BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (website_id, currency)
);

-- A physical/operational location — address, geo, hours, contact — as
-- distinct from `warehouse` (stock/fulfillment). A retail outlet that also
-- fulfills orders is both a store_location row and a warehouse row with
-- warehouse_type='RETAIL_STORE'; the two are linked by an operator, not a
-- shared table, since address/geo and inventory-fulfillment are genuinely
-- different concerns that happen to often describe the same building.
CREATE TABLE store_location (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id       UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    code           VARCHAR(60) NOT NULL,
    name           VARCHAR(120) NOT NULL,
    address_line1  VARCHAR(255) NOT NULL,
    address_line2  VARCHAR(255),
    city           VARCHAR(120) NOT NULL,
    region         VARCHAR(120),
    postal_code    VARCHAR(20),
    country        VARCHAR(2) NOT NULL,
    contact_name   VARCHAR(120),
    contact_email  VARCHAR(255),
    contact_phone  VARCHAR(30),
    latitude       NUMERIC(9, 6),
    longitude      NUMERIC(9, 6),
    timezone       VARCHAR(40) NOT NULL DEFAULT 'Asia/Kolkata',
    location_type  VARCHAR(40) NOT NULL DEFAULT 'STORE',
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    is_primary     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version    BIGINT NOT NULL DEFAULT 0,
    UNIQUE (store_id, code)
);

CREATE INDEX idx_store_location_store ON store_location(store_id);
-- The storefront's public Store Locator reads active locations only, by
-- country first (its own default filter) — this is that query's index.
CREATE INDEX idx_store_location_active_country ON store_location(country) WHERE active;

-- A customer-facing digital or sales channel — kept distinct from Website
-- per the domain split the spec itself draws (Website = a storefront;
-- Channel = a sales surface, which may or may not be a website).
CREATE TABLE store_channel (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id        UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    code            VARCHAR(60) NOT NULL,
    name            VARCHAR(120) NOT NULL,
    channel_type    VARCHAR(40) NOT NULL,
    domain          VARCHAR(255),
    base_url        VARCHAR(500),
    locale          VARCHAR(20) REFERENCES locale(code),
    currency        VARCHAR(3) REFERENCES currency(code),
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED')),
    is_primary      BOOLEAN NOT NULL DEFAULT FALSE,
    customer_facing BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version     BIGINT NOT NULL DEFAULT 0,
    UNIQUE (store_id, code)
);

-- Website <-> existing merchant_account / delivery_mode, mirroring
-- store_merchant_account's own ordered/enabled/default shape rather than
-- inventing new Payment/Delivery entities the spec's own field list
-- (enabled methods, display order, default) doesn't actually require.
CREATE TABLE website_payment_method (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    website_id            UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    merchant_account_id   UUID NOT NULL REFERENCES merchant_account(id),
    display_order         SMALLINT NOT NULL DEFAULT 0,
    is_default            BOOLEAN NOT NULL DEFAULT FALSE,
    enabled               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (website_id, merchant_account_id)
);

CREATE TABLE website_delivery_method (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    website_id        UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    delivery_mode_id  UUID NOT NULL REFERENCES delivery_mode(id),
    display_order     SMALLINT NOT NULL DEFAULT 0,
    is_default        BOOLEAN NOT NULL DEFAULT FALSE,
    enabled           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (website_id, delivery_mode_id)
);

-- ---------------------------------------------------------------- permissions
-- Following V22's own pattern exactly: explicit grants, not a dynamic
-- SELECT ... LIKE, so a later permission addition can never silently widen
-- what an existing role was actually reviewed and granted.
INSERT INTO permission (code, description) VALUES
    ('STORE_VIEW',            'View stores'),
    ('STORE_CREATE',          'Create a new store'),
    ('STORE_EDIT',            'Edit an existing store'),
    ('STORE_ARCHIVE',         'Archive a store'),
    ('STORE_LOCATION_MANAGE', 'Manage a store''s physical locations'),
    ('WEBSITE_VIEW',          'View websites'),
    ('WEBSITE_CREATE',        'Create a new website'),
    ('WEBSITE_EDIT',          'Edit an existing website'),
    ('WEBSITE_ARCHIVE',       'Archive a website'),
    ('WEBSITE_DOMAIN_MANAGE', 'Manage a website''s domain and URLs');

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'STORE_VIEW'), ('ADMIN', 'STORE_CREATE'), ('ADMIN', 'STORE_EDIT'),
    ('ADMIN', 'STORE_ARCHIVE'), ('ADMIN', 'STORE_LOCATION_MANAGE'),
    ('ADMIN', 'WEBSITE_VIEW'), ('ADMIN', 'WEBSITE_CREATE'), ('ADMIN', 'WEBSITE_EDIT'),
    ('ADMIN', 'WEBSITE_ARCHIVE'), ('ADMIN', 'WEBSITE_DOMAIN_MANAGE'),
    ('SUPER_ADMIN', 'STORE_VIEW'), ('SUPER_ADMIN', 'STORE_CREATE'), ('SUPER_ADMIN', 'STORE_EDIT'),
    ('SUPER_ADMIN', 'STORE_ARCHIVE'), ('SUPER_ADMIN', 'STORE_LOCATION_MANAGE'),
    ('SUPER_ADMIN', 'WEBSITE_VIEW'), ('SUPER_ADMIN', 'WEBSITE_CREATE'), ('SUPER_ADMIN', 'WEBSITE_EDIT'),
    ('SUPER_ADMIN', 'WEBSITE_ARCHIVE'), ('SUPER_ADMIN', 'WEBSITE_DOMAIN_MANAGE');

-- No role scoped to store/website configuration existed before this —
-- MEDIA_MANAGER (V22) is the closest precedent for "a role narrower than
-- ADMIN, for a config surface with a wide blast radius."
INSERT INTO role (code, name, description) VALUES
    ('STORE_MANAGER', 'Store Manager', 'Manages stores, websites, and store locations');

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('STORE_MANAGER', 'STORE_VIEW'), ('STORE_MANAGER', 'STORE_CREATE'), ('STORE_MANAGER', 'STORE_EDIT'),
    ('STORE_MANAGER', 'STORE_ARCHIVE'), ('STORE_MANAGER', 'STORE_LOCATION_MANAGE'),
    ('STORE_MANAGER', 'WEBSITE_VIEW'), ('STORE_MANAGER', 'WEBSITE_CREATE'), ('STORE_MANAGER', 'WEBSITE_EDIT'),
    ('STORE_MANAGER', 'WEBSITE_ARCHIVE'), ('STORE_MANAGER', 'WEBSITE_DOMAIN_MANAGE');
