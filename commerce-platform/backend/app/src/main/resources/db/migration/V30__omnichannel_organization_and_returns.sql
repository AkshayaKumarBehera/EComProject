-- V30 — Commercial organisation ownership and in-store return intake.
--
-- `organization` existed as a B2B/customer extension point.  It is now also
-- the tenant root for the commercial topology: brands, sales stores and every
-- inventory location belong to the same organisation.  The columns remain
-- nullable so an existing installation can assign its current records in a
-- deliberate data migration rather than inventing a tenant during deployment.

ALTER TABLE brand ADD COLUMN organization_id UUID REFERENCES organization(id);
ALTER TABLE store ADD COLUMN organization_id UUID REFERENCES organization(id);
ALTER TABLE warehouse ADD COLUMN organization_id UUID REFERENCES organization(id);

CREATE INDEX idx_brand_organization ON brand(organization_id);
CREATE INDEX idx_store_organization ON store(organization_id);
CREATE INDEX idx_warehouse_organization ON warehouse(organization_id);

-- The warehouse is the inventory location.  Recording the retail location
-- that accepted a return lets central OMS restock (or quarantine) there rather
-- than incorrectly crediting the original shipping warehouse.
ALTER TABLE return_request
    ADD COLUMN received_warehouse_id UUID REFERENCES warehouse(id);

CREATE INDEX idx_return_received_warehouse
    ON return_request(received_warehouse_id) WHERE received_warehouse_id IS NOT NULL;
