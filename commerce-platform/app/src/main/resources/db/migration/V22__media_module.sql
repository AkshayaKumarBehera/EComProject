-- ============================================================================
-- V22 — Media promoted to its own bounded context.
--
-- `media`/`media_rendition`/`product_media` were catalog-only tables serving a
-- single upload-to-local-disk path with no admin control over storage or URLs.
-- This migration relocates their schema (in place — same rows, same FKs,
-- widened columns) to back the new `media` Gradle module: pluggable storage
-- providers, generated variants, polymorphic assignment (product/category/
-- brand), and administrator-configurable URL resolution.
--
-- `category_media` and `review_media` are dropped outright rather than
-- migrated: a full-repo search found zero Java references to either — the
-- same "provably unused, cheaper to remove now than to leave ambiguous"
-- situation V7 already handled once for `event_outbox`. `brand.logo_media_id`
-- and `collection.hero_media_id` are left untouched: also unreferenced by any
-- Java code today, but single nullable columns rather than a competing join
-- table, and outside this migration's three requested assignment targets
-- (product/category/brand-as-a-list) — no reason to touch them here.
-- ============================================================================

DROP TABLE IF EXISTS category_media;
DROP TABLE IF EXISTS review_media;

-- --------------------------------------------------------------- media_asset
ALTER TABLE media RENAME TO media_asset;

ALTER TABLE media_asset
    ADD COLUMN media_type VARCHAR(30) NOT NULL DEFAULT 'PRODUCT_IMAGE'
        CHECK (media_type IN ('PRODUCT_IMAGE','CATEGORY_IMAGE','BRAND_IMAGE',
                               'SWATCH','BANNER','VIDEO','DOCUMENT')),
    ADD COLUMN file_name VARCHAR(255),
    ADD COLUMN alt_text VARCHAR(500),
    ADD COLUMN title VARCHAR(255),
    ADD COLUMN uploaded_by UUID,
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'READY'
        CHECK (status IN ('UPLOADED','PROCESSING','READY','FAILED','DELETED')),
    ADD COLUMN storage_provider VARCHAR(20) NOT NULL DEFAULT 'local',
    ADD COLUMN size_bytes BIGINT,
    ADD COLUMN checksum VARCHAR(128),
    -- BaseEntity columns the original table never carried.
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN row_version BIGINT NOT NULL DEFAULT 0;

-- Every row that already exists was uploaded and is being served today, so
-- 'READY'/'PRODUCT_IMAGE' are the correct defaults, not merely convenient ones.

-- ------------------------------------------------------------- media_variant
ALTER TABLE media_rendition RENAME TO media_variant;
ALTER TABLE media_variant RENAME COLUMN format TO variant_name;
ALTER TABLE media_variant RENAME CONSTRAINT media_rendition_pkey TO media_variant_pkey;
ALTER TABLE media_variant RENAME CONSTRAINT media_rendition_media_id_fkey TO media_variant_media_id_fkey;
ALTER TABLE media_variant RENAME CONSTRAINT media_rendition_media_id_format_key TO media_variant_media_id_variant_name_key;

ALTER TABLE media_variant
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'READY'
        CHECK (status IN ('UPLOADED','PROCESSING','READY','FAILED')),
    ADD COLUMN generated_at TIMESTAMPTZ,
    ADD COLUMN retry_count INT NOT NULL DEFAULT 0,
    -- media_rendition never carried timestamps at all (addRendition() was
    -- dead code — nothing in the app ever called it), so both are new.
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN row_version BIGINT NOT NULL DEFAULT 0;

-- ---------------------------------------------------------- media_assignment
ALTER TABLE product_media RENAME TO media_assignment;
ALTER TABLE media_assignment RENAME COLUMN product_id TO target_id;
ALTER TABLE media_assignment RENAME CONSTRAINT product_media_pkey TO media_assignment_pkey;
ALTER TABLE media_assignment RENAME CONSTRAINT product_media_media_id_fkey TO media_assignment_media_id_fkey;
-- target_id is polymorphic from here on (product/category/brand), so the
-- single-table foreign key no longer holds — every existing row is a
-- product, which is exactly what the dropped constraint enforced.
ALTER TABLE media_assignment DROP CONSTRAINT product_media_product_id_fkey;

-- The old constraint only ever anticipated product-gallery usage values.
-- Category and brand assignments need their own vocabulary — BANNER/ICON
-- matches the dropped category_media table's own (unused) constraint;
-- LOGO is new, for a brand's primary mark.
ALTER TABLE media_assignment DROP CONSTRAINT product_media_usage_check;
ALTER TABLE media_assignment ADD CONSTRAINT media_assignment_usage_check
    CHECK (usage IN ('GALLERY','THUMBNAIL','SWATCH','BANNER','ICON','LOGO'));

ALTER TABLE media_assignment
    ADD COLUMN target_type VARCHAR(20) NOT NULL DEFAULT 'PRODUCT'
        CHECK (target_type IN ('PRODUCT','CATEGORY','BRAND')),
    ADD COLUMN is_primary BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN row_version BIGINT NOT NULL DEFAULT 0;

-- Give "set primary" a real existing answer instead of a cold start: the
-- first-positioned image per gallery becomes primary.
UPDATE media_assignment SET is_primary = true WHERE position = 0;

ALTER INDEX idx_product_media_product RENAME TO idx_media_assignment_target;

-- ------------------------------------------------------------ configuration
CREATE TABLE media_configuration (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    storage_provider     VARCHAR(20),
    base_url             VARCHAR(500),
    cdn_url              VARCHAR(500),
    public_base_url      VARCHAR(500),
    original_path        VARCHAR(100),
    thumbnail_path       VARCHAR(100),
    small_path           VARCHAR(100),
    medium_path          VARCHAR(100),
    large_path           VARCHAR(100),
    max_file_size_bytes  BIGINT CHECK (max_file_size_bytes IS NULL OR max_file_size_bytes > 0),
    allowed_mime_types   TEXT[],
    updated_by           UUID,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version          BIGINT NOT NULL DEFAULT 0
);

COMMENT ON TABLE media_configuration IS
    'Administrator overrides only — every column is nullable and null means '
    '"defer to media.* application configuration". One logical row per '
    'deployment; row_version is the optimistic lock two admins editing at '
    'once collide on. History of changes lives in the staff audit trail '
    '(entity_type = MEDIA_CONFIGURATION), not in extra rows here.';

-- Seeded immediately, all-null, so "no row exists yet" is never a state the
-- application has to reason about — without this, the very first
-- administrator save and a concurrent second "first" save would both submit
-- row_version 0 (JPA's own starting version for a brand new row), and
-- optimistic locking could not tell them apart. With the row already
-- present, every save from this point on is a real UPDATE against a real,
-- incrementing version.
INSERT INTO media_configuration (id) VALUES (gen_random_uuid());

CREATE TABLE media_variant_setting (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    configuration_id UUID NOT NULL REFERENCES media_configuration(id) ON DELETE CASCADE,
    variant_name     VARCHAR(20) NOT NULL
        CHECK (variant_name IN ('thumbnail','small','medium','large')),
    width            INT NOT NULL CHECK (width > 0),
    height           INT NOT NULL CHECK (height > 0),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version      BIGINT NOT NULL DEFAULT 0,
    UNIQUE (configuration_id, variant_name)
);

-- --------------------------------------------------------- roles/permissions
INSERT INTO permission (code, description) VALUES
    ('MEDIA_CONFIGURATION_MANAGE', 'View and update media storage/URL configuration'),
    ('MEDIA_ASSET_MANAGE',         'Upload, replace, delete and assign media assets');

-- ADMIN/SUPER_ADMIN's grants were a snapshot of `permission` at V20 time
-- (`SELECT ... FROM permission`), not a standing "all permissions" rule —
-- every permission added since needs an explicit grant to both, same as it
-- would for any other role.
INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN',       'MEDIA_CONFIGURATION_MANAGE'), ('ADMIN',       'MEDIA_ASSET_MANAGE'),
    ('SUPER_ADMIN', 'MEDIA_CONFIGURATION_MANAGE'), ('SUPER_ADMIN', 'MEDIA_ASSET_MANAGE');

INSERT INTO role (code, name, description) VALUES
    ('MEDIA_MANAGER', 'Media Manager', 'Manages media assets and media storage/URL configuration');

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('MEDIA_MANAGER',    'MEDIA_CONFIGURATION_MANAGE'),
    ('MEDIA_MANAGER',    'MEDIA_ASSET_MANAGE'),
    ('CATALOG_MANAGER',  'MEDIA_ASSET_MANAGE'),
    ('CONTENT_MANAGER',  'MEDIA_ASSET_MANAGE'),
    ('MERCHANDISER',     'MEDIA_ASSET_MANAGE');
