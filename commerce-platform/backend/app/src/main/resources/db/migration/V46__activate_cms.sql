-- Activate the CMS model that has existed since V1. Both back-office authored
-- pages and pages synchronized from a headless CMS use this same structure.
ALTER TABLE cms_page
    ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'LOCAL'
        CHECK (source IN ('LOCAL', 'EXTERNAL')),
    ADD COLUMN external_id VARCHAR(200),
    ADD COLUMN external_provider VARCHAR(80);

CREATE UNIQUE INDEX uq_cms_page_external
    ON cms_page (store_id, external_provider, external_id)
    WHERE external_id IS NOT NULL;

CREATE INDEX idx_cms_page_delivery
    ON cms_page (store_id, code, status, valid_from, valid_to);

INSERT INTO page_template (code, name)
VALUES ('content-page', 'Content page')
ON CONFLICT (code) DO NOTHING;

INSERT INTO template_slot (template_id, slot_code, position, allowed_component_types)
SELECT id, 'main', 0, NULL FROM page_template WHERE code = 'content-page'
ON CONFLICT (template_id, slot_code) DO NOTHING;

INSERT INTO permission (code, description) VALUES
    ('CMS_CONTENT_MANAGE', 'Create, edit, import and publish CMS content')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('ADMIN', 'CMS_CONTENT_MANAGE'),
    ('SUPER_ADMIN', 'CMS_CONTENT_MANAGE'),
    ('CONTENT_MANAGER', 'CMS_CONTENT_MANAGE')
ON CONFLICT DO NOTHING;
