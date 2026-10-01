-- Shipping methods and tax, configurable per country inside each Base Store.
--
-- Until now neither could vary by country within a store. delivery_cost was
-- keyed on currency, so Germany and France — both EUR — could not be given
-- different shipping. tax_rate was keyed on country but platform-wide, so no
-- store could set its own; and only India had any rows, which meant every other
-- market was charged 0% tax.

-- --------------------------------------------------------------- shipping

-- NULL is the store-wide ladder. A country's own ladder replaces it whole for
-- that country rather than mixing with it: two ladders interleaved produce
-- thresholds nobody configured.
ALTER TABLE delivery_cost ADD COLUMN country VARCHAR(2);

ALTER TABLE delivery_cost
  DROP CONSTRAINT delivery_cost_delivery_mode_id_store_id_currency_min_order__key;
CREATE UNIQUE INDEX uq_delivery_cost_rung
  ON delivery_cost (delivery_mode_id, store_id, currency, country, min_order_value)
  NULLS NOT DISTINCT;

DROP INDEX IF EXISTS idx_delivery_cost_lookup;
CREATE INDEX idx_delivery_cost_lookup
  ON delivery_cost (store_id, currency, country, delivery_mode_id, min_order_value DESC);

-- Whether a method is offered in a country at all. Absent means inherit — a
-- method with rates is offered everywhere the store ships — so only the
-- exceptions are stored: store pickup is not offered abroad, express is not
-- offered somewhere a carrier cannot reach.
CREATE TABLE store_delivery_mode_country (
    store_id         UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    delivery_mode_id UUID NOT NULL REFERENCES delivery_mode(id) ON DELETE CASCADE,
    country          VARCHAR(2) NOT NULL,
    offered          BOOLEAN NOT NULL,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by       VARCHAR(120),
    PRIMARY KEY (store_id, delivery_mode_id, country)
);

-- -------------------------------------------------------------------- tax

-- NULL is the platform rate. A store's own rate for a class and country
-- replaces the platform's there entirely, so a store cannot half-override.
ALTER TABLE tax_rate ADD COLUMN store_id UUID REFERENCES store(id) ON DELETE CASCADE;
CREATE INDEX idx_tax_rate_store ON tax_rate (store_id, country);

-- Rates are fractions: 0.18 is 18%. The electronics seed stored 18.00, which
-- the calculator — net = gross / (1 + rate) — read as 1800%, so every
-- electronics line showed tax of roughly 95% of its price. Corrected here, and
-- the constraint below makes a percentage impossible to store again.
UPDATE tax_rate SET rate = rate / 100 WHERE rate > 1;

-- Four decimals of a fraction is two of a percentage, which is not enough once
-- countries beyond India are configured: New York City's 8.875% would store as
-- 8.88%. Six decimals holds any published rate exactly.
ALTER TABLE tax_rate ALTER COLUMN rate TYPE NUMERIC(9,6);

ALTER TABLE tax_rate ADD CONSTRAINT ck_tax_rate_is_fraction CHECK (rate >= 0 AND rate < 1);
