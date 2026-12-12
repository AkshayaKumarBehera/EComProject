-- ============================================================================
-- Apparel: the website and the markets it sells in.
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.
--
-- The same shape as electronics/store/12-website.sql and 13-website-markets.sql.
-- A country URL such as /in/apparel resolves a market through the store's
-- website, so without one the apparel store answered only the legacy X-Store
-- path. Runs after every apparel product exists (the second wave and the size
-- variants), because the last step publishes all of them to the website.
-- ============================================================================

BEGIN;

INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                     default_locale, default_currency, timezone, website_type)
SELECT s.id, 'KALA-IN-WEB', 'Kalā India', 'apparel.localhost',
       'http://apparel.localhost', 'IN', 'ACTIVE', 'en-IN', 'INR',
       'Asia/Kolkata', 'STOREFRONT'
  FROM store s
 WHERE s.code = 'IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website w WHERE w.code = 'KALA-IN-WEB');

-- A market's currency has to be one its store and website allow, so the five
-- below are enabled on both first (what V55 does for an existing apparel store).
INSERT INTO store_currency (store_id, currency)
SELECT s.id, c.currency
  FROM store s
  CROSS JOIN (VALUES ('INR'), ('USD'), ('GBP'), ('EUR'), ('SGD')) AS c(currency)
 WHERE s.code = 'IN-WEB'
ON CONFLICT DO NOTHING;

INSERT INTO website_currency (website_id, currency, enabled, is_default)
SELECT w.id, c.currency, true, c.currency = 'INR'
  FROM website w
  CROSS JOIN (VALUES ('INR'), ('USD'), ('GBP'), ('EUR'), ('SGD')) AS c(currency)
 WHERE w.code = 'KALA-IN-WEB'
ON CONFLICT (website_id, currency) DO NOTHING;

INSERT INTO website_language (website_id, locale, enabled, is_default)
SELECT w.id, 'en-IN', true, true FROM website w WHERE w.code = 'KALA-IN-WEB'
ON CONFLICT (website_id, locale) DO NOTHING;

-- India first and the default; the others are the markets the multi-currency
-- price lists (_shared/price/45-multi-currency-prices.sql) are generated for.
INSERT INTO website_market (website_id, market_id, status, is_default,
                            default_currency, default_locale)
SELECT w.id, m.id, 'ACTIVE', m.code = 'INDIA', c.currency, 'en-IN'
  FROM website w
  JOIN (VALUES ('INDIA', 'INR'), ('US', 'USD'), ('UK', 'GBP'),
               ('DE', 'EUR'), ('SG', 'SGD')) AS c(market_code, currency) ON true
  JOIN market m ON m.code = c.market_code
 WHERE w.code = 'KALA-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website_market wm
                    WHERE wm.website_id = w.id AND wm.market_id = m.id);

INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
SELECT wm.id, wm.default_currency, true, true
  FROM website_market wm
  JOIN website w ON w.id = wm.website_id
 WHERE w.code = 'KALA-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website_market_currency c
                    WHERE c.website_market_id = wm.id AND c.currency = wm.default_currency);

INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
SELECT wm.id, 'en-IN', true, true
  FROM website_market wm
  JOIN website w ON w.id = wm.website_id
 WHERE w.code = 'KALA-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website_market_language l
                    WHERE l.website_market_id = wm.id AND l.locale = 'en-IN');

-- Every product the apparel store sells is visible on its website.
INSERT INTO product_website (product_id, website_id, visible)
SELECT ps.product_id, w.id, true
  FROM product_store ps
  JOIN store s ON s.id = ps.store_id AND s.code = 'IN-WEB'
  JOIN website w ON w.code = 'KALA-IN-WEB'
 WHERE ps.visible
   AND NOT EXISTS (SELECT 1 FROM product_website pw
                    WHERE pw.product_id = ps.product_id AND pw.website_id = w.id);

COMMIT;
