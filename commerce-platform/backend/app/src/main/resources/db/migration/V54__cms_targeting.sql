-- Targeting: who a version of a page is for.
--
-- Two models were available. cms_restriction has existed since V1 (Hybris-style:
-- restriction_type, positive, config, hanging directly off a page or component)
-- and is read by nothing in the current application. Existing installations may
-- still contain rows. The ERD models the same job as a reusable
-- CMS_SEGMENT plus a CMS_PAGE_TARGET join — and reuses that same segment for
-- banners, which a restriction bolted to one page cannot do.
--
-- The reusable model wins for all new writes. Keep the legacy table intact:
-- installations upgrading from V1 may contain restrictions, and silently
-- dropping them would expose or hide content without a recoverable audit trail.
-- A later, separately reviewed migration can translate known legacy rule shapes
-- and only then remove the table.
COMMENT ON TABLE cms_restriction IS
    'Deprecated by V54. Preserved until legacy restriction rows are migrated to cms_segment/cms_page_target.';

CREATE TABLE cms_segment (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id    UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    code        VARCHAR(80) NOT NULL,
    name        VARCHAR(160) NOT NULL,
    description VARCHAR(500),

    -- What kind of signal decides membership. Only LOCATION is evaluated today;
    -- see the note on cms_page_target for why the others are modelled but must
    -- not be treated as matching.
    type        VARCHAR(20) NOT NULL
        CHECK (type IN ('LOCATION','CUSTOMER','DEVICE')),

    -- The rule, in the shape its type defines. LOCATION:
    --   {"countries": ["AE","SA"]}
    rule_json   JSONB NOT NULL DEFAULT '{}'::jsonb,

    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','INACTIVE')),

    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version BIGINT NOT NULL DEFAULT 0,

    UNIQUE (store_id, code)
);

-- Which segments a version of a page is for.
--
-- Attached to the *version*, as the ERD has it, so a targeting change is staged
-- and approved with the content it belongs to rather than going live on its own.
CREATE TABLE cms_page_target (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    page_version_id UUID NOT NULL REFERENCES cms_page_version(id) ON DELETE CASCADE,
    segment_id      UUID NOT NULL REFERENCES cms_segment(id) ON DELETE CASCADE,

    -- Include or exclude. An exclusion beats every inclusion, because "everyone
    -- in India except Kerala" is the rule people actually write, and a model
    -- that can only include forces them to enumerate the rest.
    is_included     BOOLEAN NOT NULL DEFAULT TRUE,

    -- Breaks ties between two versions a shopper matches. Higher wins.
    priority        INT NOT NULL DEFAULT 0,

    start_date      TIMESTAMPTZ,
    end_date        TIMESTAMPTZ,

    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','INACTIVE')),

    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),

    UNIQUE (page_version_id, segment_id)
);

CREATE INDEX idx_cms_page_target_version ON cms_page_target (page_version_id)
    WHERE status = 'ACTIVE';

INSERT INTO permission (code, description) VALUES
    ('CMS_SEGMENT_MANAGE', 'Create and edit content targeting segments')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'CMS_SEGMENT_MANAGE'),
    ('SUPER_ADMIN', 'CMS_SEGMENT_MANAGE'),
    ('CONTENT_MANAGER', 'CMS_SEGMENT_MANAGE'),
    ('MARKETING_MANAGER', 'CMS_SEGMENT_MANAGE')
ON CONFLICT DO NOTHING;
