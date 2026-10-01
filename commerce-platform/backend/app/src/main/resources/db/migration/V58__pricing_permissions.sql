INSERT INTO permission (code, description) VALUES
    ('PRICE_VIEW', 'View commercial prices'),
    ('PRICE_MANAGE', 'Create, edit and withdraw commercial prices'),
    ('PRICE_LIST_VIEW', 'View Price Lists'),
    ('PRICE_LIST_MANAGE', 'Create, edit and activate Price Lists'),
    ('MARKET_PRICE_MANAGE', 'Manage market-specific prices'),
    ('FX_RATE_VIEW', 'View foreign-exchange rates'),
    ('FX_RATE_MANAGE', 'Manage foreign-exchange rates'),
    ('PRICE_ROUNDING_MANAGE', 'Manage commercial price rounding rules'),
    ('B2B_PRICE_VIEW', 'View B2B prices'),
    ('B2B_PRICE_MANAGE', 'Manage organization and customer-group prices'),
    ('CONTRACT_PRICE_VIEW', 'View contract prices'),
    ('CONTRACT_PRICE_MANAGE', 'Manage contracts and contract prices'),
    ('PRICE_HISTORY_VIEW', 'View price history and audit')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_code, permission_code)
SELECT role_code, permission_code
  FROM (VALUES ('ADMIN'), ('SUPER_ADMIN')) roles(role_code)
  CROSS JOIN (VALUES
    ('PRICE_VIEW'), ('PRICE_MANAGE'), ('PRICE_LIST_VIEW'), ('PRICE_LIST_MANAGE'),
    ('MARKET_PRICE_MANAGE'), ('FX_RATE_VIEW'), ('FX_RATE_MANAGE'),
    ('PRICE_ROUNDING_MANAGE'), ('B2B_PRICE_VIEW'), ('B2B_PRICE_MANAGE'),
    ('CONTRACT_PRICE_VIEW'), ('CONTRACT_PRICE_MANAGE'), ('PRICE_HISTORY_VIEW')
  ) permissions(permission_code)
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('MERCHANDISER', 'PRICE_VIEW'),
    ('MERCHANDISER', 'PRICE_MANAGE'),
    ('MERCHANDISER', 'PRICE_LIST_VIEW'),
    ('MERCHANDISER', 'PRICE_LIST_MANAGE'),
    ('MERCHANDISER', 'MARKET_PRICE_MANAGE'),
    ('MERCHANDISER', 'FX_RATE_VIEW'),
    ('MERCHANDISER', 'B2B_PRICE_VIEW'),
    ('MERCHANDISER', 'B2B_PRICE_MANAGE'),
    ('MERCHANDISER', 'CONTRACT_PRICE_VIEW'),
    ('MERCHANDISER', 'CONTRACT_PRICE_MANAGE'),
    ('MERCHANDISER', 'PRICE_HISTORY_VIEW'),
    ('FINANCE_MANAGER', 'PRICE_VIEW'),
    ('FINANCE_MANAGER', 'PRICE_LIST_VIEW'),
    ('FINANCE_MANAGER', 'FX_RATE_VIEW'),
    ('FINANCE_MANAGER', 'PRICE_HISTORY_VIEW')
ON CONFLICT DO NOTHING;

