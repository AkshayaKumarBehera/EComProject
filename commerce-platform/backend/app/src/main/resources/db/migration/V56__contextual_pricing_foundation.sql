-- Contextual pricing foundation. The existing price_row is retained as the
-- physical Price Entry table so deployed price history and integrations remain
-- valid. Existing rows are attached to one compatibility list per currency.

CREATE TABLE b2b_contract (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                  VARCHAR(80) NOT NULL UNIQUE,
    name                  VARCHAR(160) NOT NULL,
    organization_id       UUID NOT NULL REFERENCES organization(id),
    market_id             UUID REFERENCES market(id),
    currency              VARCHAR(3) REFERENCES currency(code),
    promotion_policy      VARCHAR(40) NOT NULL DEFAULT 'NO_PROMOTIONS'
        CHECK (promotion_policy IN ('ALLOW_PROMOTIONS','NO_PROMOTIONS','SELECTED_PROMOTIONS_ONLY')),
    valid_from            TIMESTAMPTZ,
    valid_to              TIMESTAMPTZ,
    status                VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','EXPIRED','ARCHIVED')),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version           BIGINT NOT NULL DEFAULT 0,
    CHECK (valid_to IS NULL OR valid_from IS NULL OR valid_from < valid_to)
);
CREATE INDEX idx_b2b_contract_org_status ON b2b_contract (organization_id, status);

CREATE TABLE price_list (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                  VARCHAR(100) NOT NULL UNIQUE,
    name                  VARCHAR(180) NOT NULL,
    store_id              UUID REFERENCES store(id),
    website_market_id     UUID REFERENCES website_market(id),
    market_id             UUID REFERENCES market(id),
    currency              VARCHAR(3) NOT NULL REFERENCES currency(code),
    customer_type         VARCHAR(20) NOT NULL DEFAULT 'B2C'
        CHECK (customer_type IN ('ANY','B2C','B2B')),
    customer_group_id     UUID REFERENCES customer_segment(id),
    organization_id       UUID REFERENCES organization(id),
    contract_id           UUID REFERENCES b2b_contract(id),
    price_type            VARCHAR(30) NOT NULL DEFAULT 'STANDARD'
        CHECK (price_type IN ('STANDARD','MARKET','B2B','CONTRACT','FX_FALLBACK')),
    promotion_policy      VARCHAR(40) NOT NULL DEFAULT 'ALLOW_PROMOTIONS'
        CHECK (promotion_policy IN ('ALLOW_PROMOTIONS','NO_PROMOTIONS','SELECTED_PROMOTIONS_ONLY')),
    priority              INT NOT NULL DEFAULT 0,
    fx_fallback_enabled   BOOLEAN NOT NULL DEFAULT FALSE,
    valid_from            TIMESTAMPTZ,
    valid_to              TIMESTAMPTZ,
    status                VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','EXPIRED','ARCHIVED')),
    created_by            VARCHAR(120),
    updated_by            VARCHAR(120),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version           BIGINT NOT NULL DEFAULT 0,
    CHECK (valid_to IS NULL OR valid_from IS NULL OR valid_from < valid_to),
    CHECK (contract_id IS NULL OR organization_id IS NOT NULL)
);
CREATE INDEX idx_price_list_resolution
    ON price_list (currency, status, market_id, website_market_id, store_id, priority DESC);
CREATE INDEX idx_price_list_b2b
    ON price_list (contract_id, organization_id, customer_group_id, customer_type, status);

INSERT INTO price_list (code, name, currency, customer_type, price_type, priority,
                        status, created_by, updated_by)
SELECT 'LEGACY-' || currency, 'Migrated ' || currency || ' prices', currency,
       'ANY', 'STANDARD', 0, 'ACTIVE', 'flyway', 'flyway'
  FROM (SELECT DISTINCT currency FROM price_row) currencies;

ALTER TABLE price_row
    ADD COLUMN price_list_id UUID REFERENCES price_list(id),
    ADD COLUMN max_qty INT,
    ADD COLUMN price_source VARCHAR(30) NOT NULL DEFAULT 'MANUAL',
    ADD COLUMN base_price_entry_id UUID REFERENCES price_row(id),
    ADD COLUMN fx_rate_id UUID,
    ADD COLUMN fx_rate_used NUMERIC(24,12),
    ADD COLUMN fx_calculated_price NUMERIC(19,4),
    ADD COLUMN merchant_override BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN created_by VARCHAR(120),
    ADD COLUMN updated_by VARCHAR(120);

UPDATE price_row entry
   SET price_list_id = list.id
  FROM price_list list
 WHERE list.code = 'LEGACY-' || entry.currency;

-- Compatibility boundary for existing module fixtures, imports, and internal
-- writers that construct PriceRow directly. New administrative APIs always
-- name a list, but a legacy insert is atomically attached to the currency's
-- compatibility list instead of creating an orphan or forcing a flag-day
-- migration across every module.
CREATE OR REPLACE FUNCTION assign_legacy_price_list() RETURNS trigger AS $$
BEGIN
    IF NEW.price_list_id IS NULL THEN
        INSERT INTO price_list (code, name, currency, customer_type, price_type,
                                priority, status, created_by, updated_by)
        VALUES ('LEGACY-' || NEW.currency, 'Migrated ' || NEW.currency || ' prices',
                NEW.currency, 'ANY', 'STANDARD', 0, 'ACTIVE', 'compatibility', 'compatibility')
        ON CONFLICT (code) DO NOTHING;

        SELECT id INTO NEW.price_list_id
          FROM price_list
         WHERE code = 'LEGACY-' || NEW.currency;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_price_row_legacy_list
    BEFORE INSERT OR UPDATE OF price_list_id, currency ON price_row
    FOR EACH ROW EXECUTE FUNCTION assign_legacy_price_list();

ALTER TABLE price_row
    ALTER COLUMN price_list_id SET NOT NULL,
    ADD CONSTRAINT ck_price_row_quantity_range
        CHECK (min_qty >= 1 AND (max_qty IS NULL OR max_qty >= min_qty)),
    ADD CONSTRAINT ck_price_row_non_negative
        CHECK (amount >= 0 AND (mrp IS NULL OR mrp >= 0)),
    ADD CONSTRAINT ck_price_row_source
        CHECK (price_source IN ('MANUAL','FX_DERIVED','ERP','IMPORT','CONTRACT','EXTERNAL')),
    ADD CONSTRAINT ck_price_row_fx_lineage
        CHECK (price_source <> 'FX_DERIVED'
            OR (base_price_entry_id IS NOT NULL AND fx_rate_used IS NOT NULL
                AND fx_calculated_price IS NOT NULL));

CREATE INDEX idx_price_row_list_target_qty
    ON price_row (price_list_id, variant_id, product_id, price_group_id, min_qty, max_qty);

CREATE TABLE fx_rate (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    base_currency         VARCHAR(3) NOT NULL REFERENCES currency(code),
    target_currency       VARCHAR(3) NOT NULL REFERENCES currency(code),
    rate                  NUMERIC(24,12) NOT NULL CHECK (rate > 0),
    provider              VARCHAR(80) NOT NULL,
    rate_timestamp        TIMESTAMPTZ NOT NULL,
    valid_from            TIMESTAMPTZ NOT NULL,
    valid_to              TIMESTAMPTZ,
    status                VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','EXPIRED','ARCHIVED')),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version           BIGINT NOT NULL DEFAULT 0,
    CHECK (base_currency <> target_currency),
    CHECK (valid_to IS NULL OR valid_from < valid_to)
);
CREATE INDEX idx_fx_rate_resolution
    ON fx_rate (base_currency, target_currency, status, valid_from DESC, valid_to);

ALTER TABLE price_row
    ADD CONSTRAINT fk_price_row_fx_rate FOREIGN KEY (fx_rate_id) REFERENCES fx_rate(id);

CREATE TABLE price_rounding_rule (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                  VARCHAR(80) NOT NULL UNIQUE,
    currency              VARCHAR(3) REFERENCES currency(code),
    market_id             UUID REFERENCES market(id),
    strategy              VARCHAR(30) NOT NULL
        CHECK (strategy IN ('NORMAL_DECIMAL','WHOLE_NUMBER','END_99','END_95','CUSTOM')),
    rounding_mode         VARCHAR(30) NOT NULL DEFAULT 'HALF_UP',
    decimal_places        SMALLINT NOT NULL CHECK (decimal_places BETWEEN 0 AND 6),
    ending_value          NUMERIC(10,6),
    priority              INT NOT NULL DEFAULT 0,
    status                VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','ARCHIVED')),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version           BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_rounding_rule_resolution
    ON price_rounding_rule (currency, market_id, status, priority DESC);

CREATE TABLE price_audit (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    action                VARCHAR(60) NOT NULL,
    entity_type           VARCHAR(40) NOT NULL,
    entity_id             UUID NOT NULL,
    actor                 VARCHAR(160),
    source                VARCHAR(60),
    correlation_id        VARCHAR(100),
    before_state          JSONB,
    after_state           JSONB,
    occurred_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_price_audit_entity ON price_audit (entity_type, entity_id, occurred_at DESC);
CREATE INDEX idx_price_audit_correlation ON price_audit (correlation_id)
    WHERE correlation_id IS NOT NULL;

COMMENT ON TABLE price_list IS
    'Commercial pricing scope and lifecycle. Price rows are entries in a list.';
COMMENT ON COLUMN price_row.mrp IS
    'Commercial list/reference price; amount is the published selling price.';
COMMENT ON COLUMN price_row.merchant_override IS
    'Protects an FX-derived lineage from automatic regeneration after a merchant edit.';
