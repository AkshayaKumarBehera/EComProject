-- V41 — A cart line describes itself.
--
-- Today a cart line is a variant id and some money: every word a customer reads
-- comes from a live catalogue lookup at render time. So does every word anything
-- *else* reads — an abandoned-cart mail, a support screen, a cart export — none
-- of which should have to resolve a catalogue to say what was in a basket.
--
-- NOT protection against a deleted product. cart_entry.variant_id is ON DELETE
-- CASCADE, so a deleted variant takes its cart lines with it; a line cannot
-- outlive its product and these columns do not change that.
--
-- `order_entry` already carries sku, product_name, tax_rate and hsn_code. The
-- asymmetry is the point: the platform decided a line should describe itself,
-- and then only did it once the order existed.
--
-- COLUMN NAMES MIRROR order_entry deliberately (sku / product_name /
-- variant_summary rather than *_snapshot). A cart line and the order line it
-- becomes describe the same thing, and two names for one field is how mapping
-- code acquires quiet bugs.
ALTER TABLE cart_entry
    -- The style, alongside the SKU. Pricing already resolves both, and a line
    -- that knows only its variant cannot answer "other sizes of this" without
    -- another lookup.
    ADD COLUMN product_id UUID REFERENCES product(id),
    -- Denormalised from the cart. A line is quoted in one currency and carrying
    -- it makes the row self-describing in exports and support tooling, where the
    -- cart header is not always in hand.
    ADD COLUMN currency VARCHAR(3) REFERENCES currency(code),
    ADD COLUMN sku VARCHAR(80),
    ADD COLUMN product_name VARCHAR(255);

-- No variant_summary twin. order_entry has that column and OrderEntry does not
-- map it — it has never been written. Adding a cart-side copy of a field with
-- nothing to put in it would propagate a dead column rather than mirror a live
-- one, and the axis values it would hold ("Navy / M") are not on VariantSummary
-- to read. It belongs with whatever eventually resolves variant axes for display.

COMMENT ON COLUMN cart_entry.product_name IS
    'Last known product name. Refreshed while the product resolves; retained when it no longer does, so a cart still renders what the customer put in it.';
