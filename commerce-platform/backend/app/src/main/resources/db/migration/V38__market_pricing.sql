-- V38 — A selling price may differ by market.
--
-- The same SKU sells at ₹3,499 in India, $59 in the US and £49 in the UK, and
-- those are three commercial decisions rather than one number converted three
-- ways. Currency conversion from a base price is not a selling price: it lands
-- on figures no merchandiser chose, it moves with the FX rate between the
-- moment a shopper sees it and the moment they pay, and it ignores that price
-- positioning differs per market for reasons that have nothing to do with
-- exchange rates.
--
-- NULLABLE, and nothing is backfilled. A market price wins where one exists;
-- everywhere else the existing store-scoped or global row still applies exactly
-- as it does today. That is what lets markets be adopted one at a time instead
-- of requiring every price to be restated before the first market goes live.
ALTER TABLE price_row ADD COLUMN market_id UUID REFERENCES market(id);

-- Mirrors the existing (variant_id, currency, store_id) access path. The
-- candidate query filters on market alongside store, so the market column has
-- to be in the same indexes or it degrades the hottest read in the platform.
CREATE INDEX idx_price_variant_market ON price_row (variant_id, currency, market_id);
CREATE INDEX idx_price_product_market ON price_row (product_id, currency, market_id);

COMMENT ON COLUMN price_row.market_id IS
    'Market this price applies to. NULL means it applies to every market, subject to store_id.';
