CREATE TABLE search_price_projection (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id      UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    store_id        UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    website_market_id UUID REFERENCES website_market(id) ON DELETE CASCADE,
    market_id       UUID REFERENCES market(id) ON DELETE CASCADE,
    currency        VARCHAR(3) NOT NULL REFERENCES currency(code),
    price_from      NUMERIC(19,4) NOT NULL,
    price_to        NUMERIC(19,4) NOT NULL,
    highest_mrp     NUMERIC(19,4),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_search_price_projection
    ON search_price_projection
       (product_id, store_id, website_market_id, market_id, currency) NULLS NOT DISTINCT;

CREATE INDEX idx_search_price_context
    ON search_price_projection
       (store_id, website_market_id, market_id, currency, price_from, product_id);

COMMENT ON TABLE search_price_projection IS
    'Derived B2C discovery prices. Transactional and personalized prices remain owned by Pricing.';
