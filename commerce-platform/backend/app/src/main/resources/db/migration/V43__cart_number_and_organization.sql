-- V43 — A cart can be named out loud, and knows whose account it belongs to.
--
-- CART_NUMBER. An order has one; a cart does not, so nobody can refer to a cart
-- except by UUID. That matters the moment a person is involved: a shopper on the
-- phone to support, a merchandiser looking at an abandoned basket, a log line
-- somebody has to correlate. A UUID is unreadable aloud and unrecognisable on
-- sight.
--
-- Sequence-backed like order_number, not derived from the id: a human-quotable
-- reference has to be short and typo-resistant, and a truncated UUID is neither.
CREATE SEQUENCE cart_number_seq START 1000 INCREMENT 1;

ALTER TABLE cart ADD COLUMN cart_number VARCHAR(30);

-- Existing carts get one too, so the column means the same thing for every row
-- rather than only for carts created after this deploys.
UPDATE cart SET cart_number = 'CRT-' || nextval('cart_number_seq')
 WHERE cart_number IS NULL;

ALTER TABLE cart ALTER COLUMN cart_number SET NOT NULL;
CREATE UNIQUE INDEX uq_cart_number ON cart (cart_number);

-- ORGANIZATION_ID. customer_order already carries it; cart did not, so a B2B
-- basket could not say which account it was being built for until the moment it
-- became an order. Anything that needs to know before then — an approval rule, a
-- contract price, a budget check — had nowhere to read it.
--
-- Derived from the customer at creation rather than supplied by the client: a
-- request that could name its own organization could name somebody else's.
ALTER TABLE cart ADD COLUMN organization_id UUID REFERENCES organization(id);

CREATE INDEX idx_cart_organization ON cart (organization_id)
    WHERE organization_id IS NOT NULL;

COMMENT ON COLUMN cart.organization_id IS
    'The B2B account this cart is being built for, copied from the customer at creation. Null for consumer carts.';
