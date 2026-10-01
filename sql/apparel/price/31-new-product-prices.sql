-- Apparel: prices for the second wave
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

INSERT INTO price_row (product_id, currency, amount, mrp)
SELECT p.id, 'INR', s.price, s.mrp
  FROM (VALUES
    ('SAREE-MATKA-045',3499,5999), ('SAREE-LINEN-052',2199,3499), ('SAREE-ZARI-063',2999,4999),
    ('SAREE-OMBRE-071',3299,5499), ('SAREE-CHIFFON-089',2799,4499), ('SAREE-PALLU-096',2899,4699),
    ('SAREE-EMBR-104',3199,5299), ('SAREE-FUCHSIA-118',2999,4999), ('SAREE-CHAMP-127',3799,6499),
    ('SAREE-ROYAL-135',3499,5999), ('SAREE-FLORAL-142',2699,4399), ('SAREE-MINT-148',2699,4399),
    ('SAREE-MAROON-156',2999,4999), ('SAREE-PURPLE-163',3199,5299),
    ('MEN-KURTA-058',1499,2399), ('MEN-KURTA-066',1599,2599), ('MEN-KURTA-074',1399,2199),
    ('MEN-KURTA-082',1499,2399), ('MEN-KURTA-099',1399,2199)
  ) AS s(code, price, mrp)
  JOIN product p ON p.code = s.code
 WHERE NOT EXISTS (SELECT 1 FROM price_row pr WHERE pr.product_id = p.id);

COMMIT;
