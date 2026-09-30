-- Multi-currency prices, derived from the INR base.
--
-- Why this exists: the platform had nine active markets across eight currencies
-- and prices in exactly one of them. Price resolution requires an exact currency
-- match — it will not relabel ₹1,499 as "$1,499" — so every market except INDIA
-- returned no price at all, and the storefront correctly showed nothing.
--
-- This seeds what the FX generation workflow produces: a rate per currency, a
-- market-scoped Price List per currency, and one FX-derived entry per existing
-- INR entry, each carrying the lineage that makes a generated price auditable
-- (source entry, rate id, rate used, raw converted amount before rounding).
--
-- THE RATES ARE ILLUSTRATIVE. They are plausible for development, they are not
-- a feed, and they are not a commercial position. Replace them before anything
-- here is quoted to a customer.
--
-- Re-runnable: every insert is guarded, so running it twice changes nothing.

BEGIN;

-- ---------------------------------------------------------------- 1. rates
INSERT INTO fx_rate (base_currency, target_currency, rate, provider,
                     rate_timestamp, valid_from, status)
SELECT 'INR', target, rate, 'dev-seed', now(), now() - interval '1 hour', 'ACTIVE'
  FROM (VALUES
        ('USD', 0.012000::numeric), ('GBP', 0.009400), ('EUR', 0.011000),
        ('AED', 0.044100), ('AUD', 0.018200), ('CAD', 0.016400),
        ('SGD', 0.015500)
       ) AS r(target, rate)
 WHERE NOT EXISTS (
        SELECT 1 FROM fx_rate f
         WHERE f.base_currency = 'INR' AND f.target_currency = r.target
           AND f.status = 'ACTIVE');

-- --------------------------------------------------------- 2. price lists
-- One per currency, scoped to the market that uses it, so a price cannot leak
-- into a market that happens to share a currency later (EUR across DE and FR
-- is exactly that case, and each gets its own list).
INSERT INTO price_list (code, name, market_id, currency, price_type, priority,
                        status, created_by, updated_by)
SELECT m.code || '-RETAIL', m.code || ' retail prices', m.id, c.currency,
       'MARKET', 10, 'ACTIVE', 'dev-seed', 'dev-seed'
  FROM market m
  JOIN (VALUES ('US','USD'), ('UK','GBP'), ('DE','EUR'), ('FR','EUR'),
               ('GULF','AED'), ('AU','AUD'), ('CA','CAD'), ('SG','SGD')
       ) AS c(market_code, currency) ON c.market_code = m.code
 WHERE NOT EXISTS (SELECT 1 FROM price_list l WHERE l.code = m.code || '-RETAIL');

-- ------------------------------------------------------ 3. derived entries
-- Converted, then snapped to the nearer .99 — the same rule
-- DefaultPriceRoundingService applies, kept consistent so seeded data does not
-- look different from generated data. fx_calculated_price keeps the raw
-- conversion, which is what makes the rounding reviewable afterwards.
WITH converted AS (
    SELECT src.id            AS source_id,
           src.variant_id,
           src.product_id,
           src.price_group_id,
           src.min_qty,
           src.max_qty,
           src.segment_id,
           src.valid_from,
           src.valid_to,
           tgt.id            AS target_list_id,
           tgt.currency      AS target_currency,
           tgt.market_id     AS target_market_id,
           fx.id             AS fx_rate_id,
           fx.rate           AS fx_rate,
           src.amount * fx.rate AS raw_amount,
           src.mrp    * fx.rate AS raw_mrp
      FROM price_row src
      JOIN price_list base ON base.id = src.price_list_id AND base.currency = 'INR'
      JOIN price_list tgt  ON tgt.code LIKE '%-RETAIL' AND tgt.created_by = 'dev-seed'
      JOIN fx_rate fx ON fx.base_currency = 'INR'
                     AND fx.target_currency = tgt.currency
                     AND fx.status = 'ACTIVE'
     WHERE src.price_source <> 'FX_DERIVED'
),
charmed AS (
    SELECT c.*,
           -- nearest .99 to the converted amount, never negative
           CASE WHEN floor(raw_amount - 0.99) + 0.99 < 0 THEN 0.99
                WHEN (raw_amount - (floor(raw_amount - 0.99) + 0.99))
                     <= ((floor(raw_amount - 0.99) + 1.99) - raw_amount)
                THEN floor(raw_amount - 0.99) + 0.99
                ELSE floor(raw_amount - 0.99) + 1.99 END AS selling,
           CASE WHEN raw_mrp IS NULL THEN NULL
                WHEN floor(raw_mrp - 0.99) + 0.99 < 0 THEN 0.99
                WHEN (raw_mrp - (floor(raw_mrp - 0.99) + 0.99))
                     <= ((floor(raw_mrp - 0.99) + 1.99) - raw_mrp)
                THEN floor(raw_mrp - 0.99) + 0.99
                ELSE floor(raw_mrp - 0.99) + 1.99 END AS list_price
      FROM converted c
)
INSERT INTO price_row (price_list_id, variant_id, product_id, price_group_id,
                       segment_id, market_id, currency, min_qty, max_qty,
                       amount, mrp, valid_from, valid_to,
                       price_source, base_price_entry_id, fx_rate_id,
                       fx_rate_used, fx_calculated_price,
                       created_by, updated_by)
SELECT target_list_id, variant_id, product_id, price_group_id,
       segment_id, target_market_id, target_currency, min_qty, max_qty,
       selling,
       -- MRP is the maximum retail price: a converted MRP that lands below the
       -- selling price would be refused by the platform's own check, so the
       -- selling price stands in rather than seeding an illegal pair.
       CASE WHEN list_price IS NULL OR list_price < selling THEN NULL ELSE list_price END,
       valid_from, valid_to,
       'FX_DERIVED', source_id, fx_rate_id, fx_rate, raw_amount,
       'dev-seed', 'dev-seed'
  FROM charmed ch
 WHERE NOT EXISTS (
        SELECT 1 FROM price_row existing
         WHERE existing.price_list_id = ch.target_list_id
           AND existing.variant_id IS NOT DISTINCT FROM ch.variant_id
           AND existing.product_id IS NOT DISTINCT FROM ch.product_id
           AND existing.min_qty = ch.min_qty);

COMMIT;
