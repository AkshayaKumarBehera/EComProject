-- Apparel: selling entity, GST registration and merchant account
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- ------------------------------------------------- selling entity & fulfilment
-- An order cannot be placed without these: the dispatching warehouse determines
-- which GST registration invoices the sale, and the store determines which
-- merchant account receives the money. Both are enforced at placement rather
-- than discovered at reconciliation.
INSERT INTO legal_entity (code, legal_name, pan, registered_address)
VALUES ('KALA-IN', 'Kalā Retail Private Limited', 'AAACI1195H', 'Kolkata, West Bengal')
ON CONFLICT (code) DO NOTHING;

-- GST registration is per STATE. A second dispatch state means a second row here.
INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin, invoice_series_prefix)
SELECT id, '19', 'West Bengal', '19AAACI1195H1ZS', 'WB' FROM legal_entity WHERE code = 'KALA-IN'
ON CONFLICT (legal_entity_id, state_code) DO NOTHING;

-- 'stub' matches StubPaymentGateway; switch to 'razorpay' when those credentials
-- are configured. The merchant id is what a refund would be issued through.
INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
SELECT id, 'stub', 'acct_kala_in' FROM legal_entity WHERE code = 'KALA-IN'
ON CONFLICT (gateway, merchant_id) DO NOTHING;

INSERT INTO store_merchant_account (store_id, merchant_account_id, priority)
SELECT s.id, ma.id, 0
  FROM store s, merchant_account ma
 WHERE s.code = 'IN-WEB' AND ma.merchant_id = 'acct_kala_in'
ON CONFLICT (store_id, merchant_account_id) DO NOTHING;

COMMIT;
