-- Electronics: GST registration for its warehouse, and a merchant account
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.
--
-- Without these no electronics order could be placed, even once delivery was
-- priced: placement refuses a parcel from a warehouse with no GST registration
-- ("BLR-ELEC-DC has no GST registration; it cannot dispatch orders"), and with
-- no merchant account the only way to pay was cash on delivery — which is not
-- offered abroad, so outside India there was no way to pay at all.
--
-- Runs after store/11-warehouse.sql (the warehouse) and after
-- apparel/store/11-legal-entity-and-merchant.sql, which creates the selling
-- entity both stores trade under.

BEGIN;

-- The same company sells both ranges; GST is registered per state, so the
-- Bengaluru warehouse needs a Karnataka (29) registration of its own.
-- The GSTIN follows the same development placeholder as the West Bengal one
-- (PAN AAACI1195H). Replace both with the real registrations before go-live.
INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin, invoice_series_prefix)
SELECT id, '29', 'Karnataka', '29AAACI1195H1ZS', 'KA' FROM legal_entity WHERE code = 'KALA-IN'
ON CONFLICT (legal_entity_id, state_code) DO NOTHING;

UPDATE warehouse w
   SET gst_registration_id = g.id
  FROM gst_registration g
  JOIN legal_entity le ON le.id = g.legal_entity_id
 WHERE w.code = 'BLR-ELEC-DC'
   AND le.code = 'KALA-IN' AND g.state_code = '29'
   AND w.gst_registration_id IS NULL;

-- The selling entity's existing account. 'stub' matches StubPaymentGateway;
-- switch to 'razorpay' once those credentials are configured.
INSERT INTO store_merchant_account (store_id, merchant_account_id, priority)
SELECT s.id, ma.id, 0
  FROM store s, merchant_account ma
 WHERE s.code = 'IN-ELEC' AND ma.merchant_id = 'acct_kala_in'
ON CONFLICT (store_id, merchant_account_id) DO NOTHING;

COMMIT;
