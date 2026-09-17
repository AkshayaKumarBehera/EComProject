-- Phase 1 Store Management lifecycle. Keep `active` as the storefront hot-path
-- projection while the administrative model gets the full lifecycle.
ALTER TABLE store
    ADD COLUMN status VARCHAR(20);

UPDATE store SET status = CASE WHEN active THEN 'ACTIVE' ELSE 'INACTIVE' END;

ALTER TABLE store
    ALTER COLUMN status SET NOT NULL,
    ALTER COLUMN status SET DEFAULT 'DRAFT',
    ADD CONSTRAINT store_status_check
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','ARCHIVED'));

CREATE INDEX idx_store_status_updated ON store(status, updated_at DESC);
CREATE INDEX idx_store_country_updated ON store(country, updated_at DESC);
CREATE UNIQUE INDEX uq_store_lower_code ON store(lower(code));
CREATE UNIQUE INDEX uq_store_lower_name ON store(lower(name));
