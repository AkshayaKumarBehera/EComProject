-- Payment methods, and which markets offer them.
--
-- Two models existed side by side and never met. A cart stored a payment *type*
-- ('PREPAID' or 'COD'); a WebsiteMarket configured *merchant accounts*
-- (Razorpay, Stripe). Nothing connected them, so a market could restrict its
-- gateways while the cart still accepted any type — configuration that looked
-- enforced and was not.
--
--   PaymentMethod   COD, CARD, UPI, NET_BANKING   -- how the customer pays
--         |
--   MerchantAccount Razorpay, Stripe, ...         -- who processes it
--
-- A market restricts methods; routing to an account underneath stays optional,
-- because several accounts commonly serve one method for success-rate routing.

CREATE TABLE payment_method (
    code        VARCHAR(20) PRIMARY KEY,
    description VARCHAR(120) NOT NULL,
    -- COD is settled by the courier; everything else needs a gateway, and that
    -- difference decides whether a merchant account is required to offer it.
    prepaid     BOOLEAN NOT NULL
);

INSERT INTO payment_method (code, description, prepaid) VALUES
    ('COD',         'Cash on delivery',  FALSE),
    ('CARD',        'Credit or debit card', TRUE),
    ('UPI',         'UPI',               TRUE),
    ('NET_BANKING', 'Net banking',       TRUE)
ON CONFLICT (code) DO NOTHING;

-- The market's own restriction. Same three-state rule as every other override
-- in this schema:
--   no rows                -> inherit whatever the store/website makes possible
--   rows, none enabled     -> this market deliberately offers no method
--   rows                   -> only the enabled ones
CREATE TABLE website_market_payment_option (
    website_market_id  UUID NOT NULL REFERENCES website_market(id) ON DELETE CASCADE,
    method             VARCHAR(20) NOT NULL REFERENCES payment_method(code),

    enabled            BOOLEAN NOT NULL DEFAULT TRUE,
    display_order      SMALLINT NOT NULL DEFAULT 0,

    -- Optional routing. NULL means "any account this market has"; a value pins
    -- the method to one account, which is how a market sends UPI to one PSP and
    -- cards to another.
    merchant_account_id UUID REFERENCES merchant_account(id) ON DELETE SET NULL,

    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (website_market_id, method)
);

CREATE INDEX idx_wm_payment_option_market ON website_market_payment_option (website_market_id);

-- Carts and orders may now name a method rather than only a type. 'PREPAID' is
-- kept as a legacy value rather than migrated: it means "some prepaid method",
-- which is exactly what every existing row meant, and rewriting live orders to
-- a specific method would be inventing a fact nobody recorded.
ALTER TABLE cart  DROP CONSTRAINT IF EXISTS cart_payment_method_check;
ALTER TABLE cart  ADD CONSTRAINT cart_payment_method_check
    CHECK (payment_method IS NULL
        OR payment_method IN ('PREPAID','COD','CARD','UPI','NET_BANKING'));

ALTER TABLE customer_order DROP CONSTRAINT IF EXISTS customer_order_payment_method_check;
ALTER TABLE customer_order ADD CONSTRAINT customer_order_payment_method_check
    CHECK (payment_method IN ('PREPAID','COD','CARD','UPI','NET_BANKING'));
