-- V45 — Permissions for Market and WebsiteMarket management.
--
-- Seeded alongside the screens they gate, following V26's precedent: permissions
-- added ahead of the capability they describe are rows nothing enforces, and a
-- permission nothing enforces is worse than a missing one because it reads as
-- protection.
--
-- The split between MARKET_* and WEBSITE_MARKET_* follows the model. A Market is
-- shared geography — editing it changes every website that uses it — while a
-- WebsiteMarket is one site's configuration. Those are different blast radii and
-- plausibly different people.
INSERT INTO permission (code, description) VALUES
    ('MARKET_VIEW',             'View reusable Market definitions'),
    ('MARKET_CREATE',           'Create a Market'),
    ('MARKET_EDIT',             'Edit a Market'),
    ('MARKET_ACTIVATE',         'Activate or deactivate a Market'),
    ('MARKET_COUNTRY_MANAGE',   'Assign countries to a Market'),
    ('WEBSITE_MARKET_VIEW',     'View a website''s markets'),
    ('WEBSITE_MARKET_MANAGE',   'Assign and configure a market on a website'),
    ('WEBSITE_MARKET_ACTIVATE', 'Activate a market on a website, or make it the default');

INSERT INTO role_permission (role_code, permission_code)
SELECT role_code, permission_code
  FROM (VALUES
    ('ADMIN'), ('SUPER_ADMIN'), ('STORE_MANAGER')
  ) AS roles(role_code)
  CROSS JOIN (VALUES
    ('MARKET_VIEW'), ('MARKET_CREATE'), ('MARKET_EDIT'), ('MARKET_ACTIVATE'),
    ('MARKET_COUNTRY_MANAGE'), ('WEBSITE_MARKET_VIEW'), ('WEBSITE_MARKET_MANAGE'),
    ('WEBSITE_MARKET_ACTIVATE')
  ) AS perms(permission_code)
ON CONFLICT DO NOTHING;
