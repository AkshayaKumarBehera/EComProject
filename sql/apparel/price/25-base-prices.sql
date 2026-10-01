-- Apparel: INR style prices, and one variant surcharge
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

-- Style-level price, so every variant resolves.
INSERT INTO price_row (product_id, currency, amount, mrp)
SELECT p.id, 'INR', s.price, s.mrp
  FROM (VALUES
    ('KURTA-CHIK-001',1299,2199), ('KURTA-ANAR-088',2499,3999), ('KURTI-PRT-330',799,1499),
    ('SAREE-BAN-014',4999,8999), ('SAREE-CHAN-020',2899,4499), ('DRESS-FLR-220',1899,2999),
    ('TOP-EMB-155',1099,1899), ('PALAZ-SOL-077',899,1399), ('MEN-KURTA-041',1599,2499),
    ('MEN-SHIRT-012',1399,2199), ('BAG-JUTE-004',999,1699), ('JEWEL-OXI-031',649,1199)
  ) AS s(code, price, mrp)
  JOIN product p ON p.code = s.code
 WHERE NOT EXISTS (SELECT 1 FROM price_row pr WHERE pr.product_id = p.id);

-- A size surcharge on one style, so a "from ₹X" tile appears in the grid.
INSERT INTO price_row (variant_id, currency, amount, mrp)
SELECT pv.id, 'INR', 1499, 2199
  FROM product_variant pv JOIN product p ON p.id = pv.product_id
 WHERE p.code = 'KURTA-CHIK-001' AND pv.sku LIKE '%MAROON'
   AND NOT EXISTS (SELECT 1 FROM price_row pr WHERE pr.variant_id = pv.id);

COMMIT;
