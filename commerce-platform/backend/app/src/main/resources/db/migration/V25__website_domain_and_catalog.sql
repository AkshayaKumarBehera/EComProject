-- ============================================================================
-- V25 — Store Management, phase 2: multi-domain Websites, per-website catalog
-- visibility, and full Language/Currency management (website_language/
-- website_currency already exist from V24 — this migration is schema for the
-- two genuinely new pieces Phase 2 needs).
--
-- Multi-domain: `website.domain` (V24) stays exactly as it is — a denormalized
-- "current primary domain" every existing check (uniqueness, activation)
-- already reads. `website_domain` is the real one-to-many underneath it; the
-- two are kept in sync by the service layer's setPrimary operation, not by a
-- trigger, since the same write already runs in the same transaction.
--
-- Catalog visibility: mirrors `product_store` exactly, one level over — this
-- codebase has one shared catalog with per-site visibility rather than N
-- named catalogs (see V19 and V24's own notes on the same point), so a
-- website's "catalog" is which products are visible in it, not a Catalog
-- entity.
-- ============================================================================

CREATE TABLE website_domain (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    website_id   UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    domain       VARCHAR(255) NOT NULL UNIQUE,
    is_primary   BOOLEAN NOT NULL DEFAULT FALSE,
    verified     BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_website_domain_website ON website_domain(website_id);
-- At most one primary per website — setPrimary demotes the sibling in the
-- same transaction before this could ever be violated.
CREATE UNIQUE INDEX uq_website_domain_primary ON website_domain(website_id) WHERE is_primary;

-- Backfill: every existing website's own `domain` column becomes its first,
-- primary, pre-verified row here — nothing about the existing scalar model
-- changes from an operator's point of view.
INSERT INTO website_domain (website_id, domain, is_primary, verified, verified_at)
SELECT id, domain, TRUE, TRUE, now() FROM website;

-- Product visibility per website, structurally identical to product_store.
CREATE TABLE product_website (
    product_id    UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    website_id    UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    visible       BOOLEAN NOT NULL DEFAULT FALSE,
    published_at  TIMESTAMPTZ,
    PRIMARY KEY (product_id, website_id)
);

CREATE INDEX idx_product_website_visible ON product_website(website_id) WHERE visible;

INSERT INTO permission (code, description) VALUES
    ('WEBSITE_CATALOG_MANAGE', 'Manage which products are visible on a website');

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'WEBSITE_CATALOG_MANAGE'),
    ('SUPER_ADMIN', 'WEBSITE_CATALOG_MANAGE'),
    ('STORE_MANAGER', 'WEBSITE_CATALOG_MANAGE');
