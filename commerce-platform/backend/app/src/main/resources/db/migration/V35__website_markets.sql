-- Multi-country storefront foundation.
-- Market is reusable geography/commercial intent; WebsiteMarket owns how one
-- Website uses it. Country remains an ISO alpha-2 code because this schema has
-- no country reference table. Currency and language reuse existing references.

-- V2 already introduced a single-country Market keyed by code. Evolve it in
-- place so store.market_code, tax_regime and url_prefix keep working while the
-- new UUID gives WebsiteMarket a stable surrogate relationship key.
ALTER TABLE store DROP CONSTRAINT store_market_code_fkey;

ALTER TABLE market
    ADD COLUMN id UUID DEFAULT gen_random_uuid(),
    ADD COLUMN status VARCHAR(20),
    ADD COLUMN timezone VARCHAR(40),
    ALTER COLUMN code TYPE VARCHAR(60),
    ALTER COLUMN name TYPE VARCHAR(120),
    ALTER COLUMN country DROP NOT NULL,
    ALTER COLUMN default_currency DROP NOT NULL,
    ALTER COLUMN default_locale DROP NOT NULL,
    ALTER COLUMN url_prefix TYPE VARCHAR(60);

ALTER TABLE store ALTER COLUMN market_code TYPE VARCHAR(60);
ALTER TABLE store ADD CONSTRAINT store_market_code_fkey
    FOREIGN KEY (market_code) REFERENCES market(code);

UPDATE market SET status = CASE WHEN active THEN 'ACTIVE' ELSE 'INACTIVE' END;

ALTER TABLE market
    ALTER COLUMN id SET NOT NULL,
    ALTER COLUMN status SET NOT NULL,
    ALTER COLUMN status SET DEFAULT 'DRAFT',
    ADD CONSTRAINT market_id_unique UNIQUE (id),
    ADD CONSTRAINT market_status_check
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','ARCHIVED'));

CREATE UNIQUE INDEX uq_market_code_lower ON market(lower(code));
CREATE INDEX idx_market_status_updated ON market(status, updated_at DESC);

CREATE TABLE market_country (
    market_id      UUID NOT NULL REFERENCES market(id) ON DELETE CASCADE,
    country_code   VARCHAR(2) NOT NULL,
    is_default     BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (market_id, country_code),
    CONSTRAINT market_country_code_format CHECK (country_code ~ '^[A-Z]{2}$')
);

CREATE UNIQUE INDEX uq_market_country_default
    ON market_country(market_id) WHERE is_default;

CREATE TABLE website_market (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    website_id        UUID NOT NULL REFERENCES website(id) ON DELETE CASCADE,
    market_id         UUID NOT NULL REFERENCES market(id),
    status            VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','ARCHIVED')),
    is_default        BOOLEAN NOT NULL DEFAULT FALSE,
    default_currency  VARCHAR(3) REFERENCES currency(code),
    default_locale    VARCHAR(20) REFERENCES locale(code),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version       BIGINT NOT NULL DEFAULT 0,
    UNIQUE (website_id, market_id)
);

CREATE UNIQUE INDEX uq_website_market_default
    ON website_market(website_id) WHERE is_default;
CREATE INDEX idx_website_market_market ON website_market(market_id);
CREATE INDEX idx_website_market_status ON website_market(website_id, status);

CREATE TABLE website_market_currency (
    website_market_id UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    currency          VARCHAR(3) NOT NULL REFERENCES currency(code),
    enabled           BOOLEAN NOT NULL DEFAULT TRUE,
    is_default        BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (website_market_id, currency)
);

CREATE UNIQUE INDEX uq_website_market_currency_default
    ON website_market_currency(website_market_id) WHERE is_default;

CREATE TABLE website_market_language (
    website_market_id UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    locale            VARCHAR(20) NOT NULL REFERENCES locale(code),
    enabled           BOOLEAN NOT NULL DEFAULT TRUE,
    is_default        BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (website_market_id, locale)
);

CREATE UNIQUE INDEX uq_website_market_language_default
    ON website_market_language(website_market_id) WHERE is_default;
