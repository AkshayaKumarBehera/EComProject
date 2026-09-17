-- V40 — Carts and orders record the commercial context they were built in.
--
-- A cart currently knows its store, currency and locale. That was enough while a
-- store was the only scope; with markets it is not, and the gap is not cosmetic:
-- there is no way to detect that a cart was priced in one market and is now
-- being checked out in another, because the cart never recorded which market it
-- was priced in.
--
-- ORDERS ARE DIFFERENT FROM CARTS. A cart's context is current and may change
-- when the shopper switches market. An order's is historical and must never
-- change again: deriving an old order's market from today's website
-- configuration would rewrite history every time somebody edits a market, and
-- the figures on a year-old invoice would stop matching the order beside it.

-- ------------------------------------------------------------------- cart
ALTER TABLE cart
    ADD COLUMN website_id UUID REFERENCES website(id),
    ADD COLUMN market_id  UUID REFERENCES market(id),
    ADD COLUMN website_market_id UUID REFERENCES website_market(id),
    -- The delivery destination the cart was priced for. Separate from the
    -- market: a market may cover several countries and tax follows the
    -- destination, not the market.
    ADD COLUMN country VARCHAR(2) REFERENCES country(code);

-- Finding "carts built in a market that has since changed" is the whole point
-- of recording it, so it needs to be queryable.
CREATE INDEX idx_cart_market ON cart (market_id) WHERE market_id IS NOT NULL;

-- ----------------------------------------------------------------- order
-- Codes as well as ids. An id answers "which row", a code answers "which market"
-- to a human reading an order a year later — and it survives the market row
-- being archived or renamed, which an id alone does not.
ALTER TABLE customer_order
    ADD COLUMN website_id  UUID REFERENCES website(id),
    ADD COLUMN market_id   UUID REFERENCES market(id),
    ADD COLUMN website_market_id UUID REFERENCES website_market(id),
    ADD COLUMN channel_id  UUID REFERENCES store_channel(id),
    ADD COLUMN market_code VARCHAR(60),
    ADD COLUMN website_code VARCHAR(60);

CREATE INDEX idx_order_market ON customer_order (market_id) WHERE market_id IS NOT NULL;

COMMENT ON COLUMN customer_order.market_code IS
    'The market code as it stood when the order was placed. Historical: never recomputed from current configuration.';
COMMENT ON COLUMN cart.website_market_id IS
    'The Market-on-Website this cart was priced against. A change requires revalidation, never silent reuse.';
