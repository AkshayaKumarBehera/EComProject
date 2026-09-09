-- ============================================================================
-- V20 — Roles and permissions as data, not a hardcoded four-value list.
--
-- staff_role.role has been a CHECK-constrained string since V10: a real
-- design choice at the time (four roles, "if everyone is an administrator,
-- 'who could have done this' always answers 'anyone'"), but a schema change
-- was the only way to add a fifth. This migration does not touch that
-- decision or any existing behaviour — every current hasRole/hasAnyRole
-- check in SecurityConfig keeps working exactly as it does today, and every
-- existing staff_role row already satisfies the new foreign key. What it
-- adds is the ability to define a role's *name* and its *granted
-- permissions* as data a Role screen can manage, and a wider vocabulary of
-- roles (from the Backoffice RBAC brief) available to assign — without yet
-- rewiring a single endpoint's authorization check to read from it. That
-- rewiring (route-level hasRole -> permission-level @PreAuthorize) is real,
-- separate, follow-on work; this migration only builds the seam it will
-- eventually plug into, per the "build the abstract permission check first"
-- principle in wave5-backoffice-architecture.md §9.
-- ============================================================================

CREATE TABLE permission (
    code        VARCHAR(60) PRIMARY KEY,
    description VARCHAR(300) NOT NULL
);

CREATE TABLE role (
    code        VARCHAR(40) PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(300),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE role_permission (
    role_code       VARCHAR(40) NOT NULL REFERENCES role(code) ON DELETE CASCADE,
    permission_code VARCHAR(60) NOT NULL REFERENCES permission(code) ON DELETE CASCADE,
    PRIMARY KEY (role_code, permission_code)
);

-- ---------------------------------------------------------------- permissions
INSERT INTO permission (code, description) VALUES
    ('PRODUCT_VIEW',      'View products, whatever their publish status'),
    ('PRODUCT_CREATE',    'Create a new product'),
    ('PRODUCT_EDIT',      'Edit an existing product''s fields, variants and media'),
    ('PRODUCT_DELETE',    'Permanently remove a product'),
    ('PRODUCT_PUBLISH',   'Change a product''s publish/visibility state'),
    ('ORDER_VIEW',        'View any customer''s orders'),
    ('ORDER_CANCEL',      'Cancel an order'),
    ('ORDER_REFUND',      'Issue a refund against an order'),
    ('CUSTOMER_VIEW',     'View customer accounts and their PII'),
    ('CUSTOMER_EDIT',     'Edit a customer account (never their password directly)'),
    ('INVENTORY_VIEW',    'View stock levels'),
    ('INVENTORY_ADJUST',  'Adjust on-hand stock (receive, correct, mark damaged)'),
    ('PROMOTION_VIEW',    'View promotions and their rules'),
    ('PROMOTION_CREATE',  'Author a promotion'),
    ('PROMOTION_APPROVE', 'Approve a promotion someone else authored'),
    ('PROMOTION_ACTIVATE','Move an approved promotion live'),
    ('VOUCHER_CREATE',    'Create voucher campaigns and codes'),
    ('REPORT_VIEW',       'View operational and financial reports'),
    ('AUDIT_VIEW',        'View the staff audit trail'),
    ('USER_MANAGE',       'Create, suspend and reassign roles for staff accounts'),
    ('ROLE_MANAGE',       'Create/edit roles and grant or revoke their permissions');

-- --------------------------------------------------------------------- roles
-- The four already in production, unchanged in meaning — see StaffRoles.java.
INSERT INTO role (code, name, description) VALUES
    ('ADMIN',            'Admin',             'Everything, including managing other operators'),
    ('MERCHANDISER',     'Merchandiser',      'Products, categories, attributes, media and prices'),
    ('INVENTORY',        'Inventory',         'Stock receipts, counts and safety stock'),
    ('CUSTOMER_SERVICE', 'Customer Service',  'Orders and customers, for support');

INSERT INTO role_permission (role_code, permission_code)
SELECT 'ADMIN', code FROM permission;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('MERCHANDISER', 'PRODUCT_VIEW'), ('MERCHANDISER', 'PRODUCT_CREATE'),
    ('MERCHANDISER', 'PRODUCT_EDIT'), ('MERCHANDISER', 'PRODUCT_PUBLISH'),
    ('MERCHANDISER', 'PROMOTION_VIEW'), ('MERCHANDISER', 'PROMOTION_CREATE'),
    ('MERCHANDISER', 'VOUCHER_CREATE'), ('MERCHANDISER', 'REPORT_VIEW'),
    ('INVENTORY', 'INVENTORY_VIEW'), ('INVENTORY', 'INVENTORY_ADJUST'),
    ('INVENTORY', 'PRODUCT_VIEW'),
    ('CUSTOMER_SERVICE', 'CUSTOMER_VIEW'), ('CUSTOMER_SERVICE', 'CUSTOMER_EDIT'),
    ('CUSTOMER_SERVICE', 'ORDER_VIEW'), ('CUSTOMER_SERVICE', 'PRODUCT_VIEW');

-- The wider vocabulary from the Backoffice RBAC brief. Available to assign
-- from day one; separation-of-duties is applied the same way the returns
-- flow already applies it (inspect vs refund are different roles there) —
-- the person authoring a promotion is not also the one approving it, and
-- support that can see an order is not automatically the one who can
-- cancel or refund it.
INSERT INTO role (code, name, description) VALUES
    ('SUPER_ADMIN',      'Super Admin',       'Every permission, including role management'),
    ('CATALOG_MANAGER',  'Catalog Manager',   'Owns the product catalogue end to end'),
    ('PRODUCT_MANAGER',  'Product Manager',   'Owns individual products, including removal'),
    ('ORDER_MANAGER',    'Order Manager',     'Runs day-to-day order operations'),
    ('INVENTORY_MANAGER','Inventory Manager', 'Owns stock accuracy'),
    ('MARKETING_MANAGER','Marketing Manager', 'Authors promotions and vouchers, does not approve them'),
    ('CUSTOMER_SUPPORT', 'Customer Support',  'Helps customers; cannot cancel or refund orders'),
    ('FINANCE_MANAGER',  'Finance Manager',   'Refunds and financial reporting'),
    ('CONTENT_MANAGER',  'Content Manager',   'Edits product copy; cannot create, delete or publish'),
    ('REPORT_VIEWER',    'Report Viewer',     'Read-only access to reports');

INSERT INTO role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', code FROM permission;

INSERT INTO role_permission (role_code, permission_code) VALUES
    ('CATALOG_MANAGER', 'PRODUCT_VIEW'), ('CATALOG_MANAGER', 'PRODUCT_CREATE'),
    ('CATALOG_MANAGER', 'PRODUCT_EDIT'), ('CATALOG_MANAGER', 'PRODUCT_PUBLISH'),
    ('PRODUCT_MANAGER', 'PRODUCT_VIEW'), ('PRODUCT_MANAGER', 'PRODUCT_CREATE'),
    ('PRODUCT_MANAGER', 'PRODUCT_EDIT'), ('PRODUCT_MANAGER', 'PRODUCT_PUBLISH'),
    ('PRODUCT_MANAGER', 'PRODUCT_DELETE'),
    ('ORDER_MANAGER', 'ORDER_VIEW'), ('ORDER_MANAGER', 'ORDER_CANCEL'),
    ('ORDER_MANAGER', 'ORDER_REFUND'),
    ('INVENTORY_MANAGER', 'INVENTORY_VIEW'), ('INVENTORY_MANAGER', 'INVENTORY_ADJUST'),
    ('INVENTORY_MANAGER', 'PRODUCT_VIEW'),
    ('MARKETING_MANAGER', 'PROMOTION_VIEW'), ('MARKETING_MANAGER', 'PROMOTION_CREATE'),
    ('MARKETING_MANAGER', 'PROMOTION_ACTIVATE'), ('MARKETING_MANAGER', 'VOUCHER_CREATE'),
    ('CUSTOMER_SUPPORT', 'CUSTOMER_VIEW'), ('CUSTOMER_SUPPORT', 'CUSTOMER_EDIT'),
    ('CUSTOMER_SUPPORT', 'ORDER_VIEW'),
    ('FINANCE_MANAGER', 'ORDER_VIEW'), ('FINANCE_MANAGER', 'ORDER_REFUND'),
    ('FINANCE_MANAGER', 'REPORT_VIEW'),
    ('CONTENT_MANAGER', 'PRODUCT_VIEW'), ('CONTENT_MANAGER', 'PRODUCT_EDIT'),
    ('REPORT_VIEWER', 'REPORT_VIEW');

-- ------------------------------------------------------------- staff_role FK
-- Drops the fixed four-value CHECK in favour of a foreign key into role.code
-- — strictly safer (referential integrity instead of a list someone has to
-- remember to widen) and behaviourally identical: every existing row's value
-- is already a code seeded above.
ALTER TABLE staff_role DROP CONSTRAINT staff_role_role_check;
ALTER TABLE staff_role
    ADD CONSTRAINT staff_role_role_fkey FOREIGN KEY (role) REFERENCES role(code);
