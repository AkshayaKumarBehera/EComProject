-- Mutable cart calculation provenance and immutable order commercial snapshots.

ALTER TABLE cart_entry
    ADD COLUMN list_price NUMERIC(19,4),
    ADD COLUMN effective_unit_price NUMERIC(19,4),
    ADD COLUMN price_source VARCHAR(30),
    ADD COLUMN price_list_id UUID REFERENCES price_list(id) ON DELETE SET NULL,
    ADD COLUMN price_entry_id UUID REFERENCES price_row(id) ON DELETE SET NULL,
    ADD COLUMN price_calculated_at TIMESTAMPTZ;

UPDATE cart_entry
   SET list_price = base_unit_price,
       effective_unit_price = base_unit_price,
       price_source = 'MANUAL',
       price_calculated_at = updated_at;

ALTER TABLE cart_entry
    ALTER COLUMN list_price SET NOT NULL,
    ALTER COLUMN effective_unit_price SET NOT NULL,
    ALTER COLUMN price_source SET NOT NULL,
    ADD CONSTRAINT ck_cart_entry_price_source
        CHECK (price_source IN ('MANUAL','FX_DERIVED','ERP','IMPORT','CONTRACT','EXTERNAL'));

ALTER TABLE order_entry
    ADD COLUMN list_price NUMERIC(19,4),
    ADD COLUMN effective_unit_price NUMERIC(19,4),
    ADD COLUMN price_source VARCHAR(30),
    ADD COLUMN price_list_id UUID REFERENCES price_list(id) ON DELETE SET NULL,
    ADD COLUMN price_entry_id UUID REFERENCES price_row(id) ON DELETE SET NULL,
    ADD COLUMN price_calculated_at TIMESTAMPTZ;

-- Compatibility for reporting/import fixtures and older integrations that
-- still insert an order line using the pre-snapshot column set. New order
-- placement always supplies these values explicitly; this trigger copies the
-- accepted unit amount rather than inventing zero-valued history.
CREATE OR REPLACE FUNCTION populate_legacy_order_price_snapshot() RETURNS trigger AS $$
BEGIN
    NEW.list_price := COALESCE(NEW.list_price, NEW.base_unit_price);
    NEW.effective_unit_price := COALESCE(NEW.effective_unit_price, NEW.base_unit_price);
    NEW.price_source := COALESCE(NEW.price_source, 'MANUAL');
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_order_entry_legacy_price_snapshot
    BEFORE INSERT ON order_entry
    FOR EACH ROW EXECUTE FUNCTION populate_legacy_order_price_snapshot();

UPDATE order_entry
   SET list_price = base_unit_price,
       effective_unit_price = base_unit_price,
       price_source = 'MANUAL';

ALTER TABLE order_entry
    ALTER COLUMN list_price SET NOT NULL,
    ALTER COLUMN effective_unit_price SET NOT NULL,
    ALTER COLUMN price_source SET NOT NULL,
    ADD CONSTRAINT ck_order_entry_price_source
        CHECK (price_source IN ('MANUAL','FX_DERIVED','ERP','IMPORT','CONTRACT','EXTERNAL'));

CREATE INDEX idx_cart_entry_price_reference ON cart_entry (price_entry_id)
    WHERE price_entry_id IS NOT NULL;
CREATE INDEX idx_order_entry_price_reference ON order_entry (price_entry_id)
    WHERE price_entry_id IS NOT NULL;
