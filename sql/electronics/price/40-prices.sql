-- Electronics: INR authored, other currencies FX-derived
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- Refuses to run rather than silently producing INR-only data. Without the FX
-- rates this store would be priced in India alone, and every other market would
-- show no price at all — which reads as a broken storefront rather than as a
-- missing seed.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM fx_rate WHERE base_currency = 'INR' AND status = 'ACTIVE') THEN
        RAISE EXCEPTION
            'No active INR FX rates. Run _shared/price/45-multi-currency-prices.sql first, or '
            'this store would be priced in INR only and every other market would show no price.';
    END IF;
END $$;

-- --------------------------------------------------------------- 9. prices
-- INR authored: these are commercial decisions, not conversions.
INSERT INTO price_row (price_list_id, variant_id, currency, amount, mrp, min_qty,
                       created_by, updated_by)
SELECT l.id, pv.id, 'INR', pr.amount, pr.mrp, 1, 'dev-seed', 'dev-seed'
  FROM price_list l
  JOIN (VALUES
        ('ELEC-HP-ANC-001',  12999.00::numeric, 15999.00::numeric),
        ('ELEC-SPK-BT-002',   4999.00,           6499.00),
        ('ELEC-EAR-TWS-003',  6999.00,           8999.00),
        ('ELEC-PWR-BNK-004',  1999.00,           2499.00)
       ) AS pr(code, amount, mrp) ON true
  JOIN product p ON p.code = pr.code
  JOIN product_variant pv ON pv.product_id = p.id
 WHERE l.code = 'LEGACY-INR'
   AND NOT EXISTS (SELECT 1 FROM price_row r
                    WHERE r.variant_id = pv.id AND r.currency = 'INR' AND r.min_qty = 1);

-- The other four derived from those, at the seeded rates, snapped to the
-- nearer .99 — the same rule DefaultPriceRoundingService applies, so seeded
-- data is indistinguishable from generated data. fx_calculated_price keeps the
-- raw conversion so the rounding stays reviewable.
WITH converted AS (
    SELECT src.id AS source_id, src.variant_id, src.min_qty,
           tgt.id AS target_list_id, tgt.currency AS target_currency,
           tgt.market_id AS target_market_id,
           fx.id AS fx_rate_id, fx.rate AS fx_rate,
           src.amount * fx.rate AS raw_amount,
           src.mrp    * fx.rate AS raw_mrp
      FROM price_row src
      JOIN price_list base ON base.id = src.price_list_id AND base.currency = 'INR'
      JOIN product_variant pv ON pv.id = src.variant_id
      JOIN product p ON p.id = pv.product_id AND p.code LIKE 'ELEC-%'
      JOIN price_list tgt ON tgt.code IN ('US-RETAIL', 'UK-RETAIL', 'DE-RETAIL', 'SG-RETAIL')
      JOIN fx_rate fx ON fx.base_currency = 'INR'
                     AND fx.target_currency = tgt.currency
                     AND fx.status = 'ACTIVE'
     WHERE src.price_source <> 'FX_DERIVED'
),
charmed AS (
    SELECT c.*,
           CASE WHEN floor(raw_amount - 0.99) + 0.99 < 0 THEN 0.99
                WHEN (raw_amount - (floor(raw_amount - 0.99) + 0.99))
                     <= ((floor(raw_amount - 0.99) + 1.99) - raw_amount)
                THEN floor(raw_amount - 0.99) + 0.99
                ELSE floor(raw_amount - 0.99) + 1.99 END AS selling,
           CASE WHEN raw_mrp IS NULL THEN NULL
                WHEN (raw_mrp - (floor(raw_mrp - 0.99) + 0.99))
                     <= ((floor(raw_mrp - 0.99) + 1.99) - raw_mrp)
                THEN floor(raw_mrp - 0.99) + 0.99
                ELSE floor(raw_mrp - 0.99) + 1.99 END AS list_price
      FROM converted c
)
INSERT INTO price_row (price_list_id, variant_id, market_id, currency, min_qty,
                       amount, mrp, price_source, base_price_entry_id, fx_rate_id,
                       fx_rate_used, fx_calculated_price, created_by, updated_by)
SELECT target_list_id, variant_id, target_market_id, target_currency, min_qty,
       selling,
       CASE WHEN list_price IS NULL OR list_price < selling THEN NULL ELSE list_price END,
       'FX_DERIVED', source_id, fx_rate_id, fx_rate, raw_amount, 'dev-seed', 'dev-seed'
  FROM charmed ch
 WHERE NOT EXISTS (SELECT 1 FROM price_row r
                    WHERE r.price_list_id = ch.target_list_id
                      AND r.variant_id = ch.variant_id
                      AND r.min_qty = ch.min_qty);


COMMIT;
