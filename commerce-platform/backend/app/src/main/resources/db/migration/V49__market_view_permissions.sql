-- Grant the market *read* permissions to the roles that could already read markets.
--
-- Until now the route rules named roles directly and role_permission was never
-- consulted, so the two were free to disagree — and they did. The rule allowed
-- ADMIN, STORE_MANAGER and MERCHANDISER to read markets, with a comment
-- explaining why ("a merchandiser choosing a market for a promotion needs to see
-- them, not edit them"), while V45 granted MARKET_VIEW to only the first two.
--
-- Now that authorisation reads the table, that gap is a regression rather than a
-- curiosity: a merchandiser who could open the market list yesterday gets a 403
-- today. This makes the table say what the rules always meant.
--
-- MARKETING_MANAGER is included for the same reason: it could already read
-- /admin/v1/websites/**, which the website-market routes sit under.
INSERT INTO role_permission (role_code, permission_code)
SELECT role_code, permission_code
  FROM (VALUES
    ('MERCHANDISER'), ('MARKETING_MANAGER')
  ) AS roles(role_code)
  CROSS JOIN (VALUES
    ('MARKET_VIEW'), ('WEBSITE_MARKET_VIEW')
  ) AS perms(permission_code)
ON CONFLICT DO NOTHING;
