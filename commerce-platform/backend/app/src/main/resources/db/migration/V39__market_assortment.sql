-- V39 — A product may be sold in some markets and not others.
--
-- The same Classic Linen Shirt is ACTIVE in India and the US and INACTIVE in
-- the UK. That is one product with three availability decisions, not three
-- products: duplicating the record per market would fork its copy, its media,
-- its reviews and its taxonomy, and they would drift apart within a season.
--
-- WITHDRAWAL, NOT GRANT. A row here can only take a product out of a market;
-- it can never put one into a market the store has not published. Availability
-- therefore reads as:
--
--     product_store.visible AND NOT withdrawn-in-this-market
--
-- The direction matters. If a market row could grant, a market misconfiguration
-- would expose unpublished product — the same subset rule that governs payment
-- and delivery overrides, for the same reason: a child narrows its parent and
-- never widens it.
--
-- Absence means available, which is what makes this adoptable: every existing
-- product stays exactly as visible as it is today, and a market only diverges
-- once somebody withdraws something in it deliberately.
CREATE TABLE product_market (
    product_id   UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    market_id    UUID NOT NULL REFERENCES market(id) ON DELETE CASCADE,
    available    BOOLEAN NOT NULL DEFAULT true,
    withdrawn_at TIMESTAMPTZ,
    withdrawn_by VARCHAR(120),
    PRIMARY KEY (product_id, market_id)
);

-- The read is "is this product withdrawn in this market", asked once per
-- listing query as a NOT EXISTS. Partial, because only the withdrawn rows are
-- ever looked up — an available row is indistinguishable from no row at all.
CREATE INDEX idx_product_market_withdrawn
    ON product_market (market_id, product_id) WHERE NOT available;

COMMENT ON TABLE product_market IS
    'Per-market withdrawal. A row can remove a product from a market, never add one: effective availability is product_store.visible AND NOT withdrawn here.';
