-- ============================================================================
-- V5 — Cash on delivery as a cart-total concern.
--
-- COD is not merely a payment choice in India: it carries a surcharge, it is
-- capped by order value because return-to-origin risk rises sharply on high-value
-- COD parcels, and it is not offered everywhere. All three affect the total the
-- customer is quoted, so they belong to the cart calculation rather than waiting
-- for the payment integration in Wave 3.
--
-- The delivery threshold ladder itself already exists as `delivery_cost`
-- (min_order_value -> cost), so nothing new is needed for free-shipping tiers.
-- ============================================================================

ALTER TABLE store
    ADD COLUMN cod_enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN cod_surcharge       NUMERIC(19,4) NOT NULL DEFAULT 0
        CHECK (cod_surcharge >= 0),
    -- NULL = no cap. Above this, only prepaid is offered.
    ADD COLUMN cod_max_order_value NUMERIC(19,4)
        CHECK (cod_max_order_value IS NULL OR cod_max_order_value > 0);

ALTER TABLE cart
    -- NULL until the customer chooses; the cart still quotes a prepaid total.
    ADD COLUMN payment_method VARCHAR(20)
        CHECK (payment_method IS NULL OR payment_method IN ('PREPAID','COD')),
    ADD COLUMN cod_surcharge  NUMERIC(19,4) NOT NULL DEFAULT 0;

ALTER TABLE customer_order
    ADD COLUMN payment_method VARCHAR(20) NOT NULL DEFAULT 'PREPAID'
        CHECK (payment_method IN ('PREPAID','COD')),
    -- Snapshot, like every other money field on an order: the store's surcharge
    -- can change tomorrow without altering what this customer was charged.
    ADD COLUMN cod_surcharge  NUMERIC(19,4) NOT NULL DEFAULT 0;

-- The ladder is read on every cart mutation, so it gets its own index.
CREATE INDEX idx_delivery_cost_lookup
    ON delivery_cost(store_id, currency, delivery_mode_id, min_order_value DESC);
