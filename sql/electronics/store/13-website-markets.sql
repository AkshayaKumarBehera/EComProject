-- Electronics: markets, currencies and languages
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ------------------------------------------------------- 7. website markets
-- The same market rows the apparel site uses. Markets are global; a website
-- chooses which of them it serves, which is what lets two brands share one
-- definition of "the UK" rather than each inventing their own.
INSERT INTO website_market (website_id, market_id, status, is_default,
                            default_currency, default_locale)
SELECT w.id, m.id, 'ACTIVE', m.code = 'INDIA', c.currency, 'en-IN'
  FROM website w
  JOIN (VALUES ('INDIA', 'INR'), ('US', 'USD'), ('UK', 'GBP'),
               ('DE', 'EUR'), ('SG', 'SGD')) AS c(market_code, currency) ON true
  JOIN market m ON m.code = c.market_code
 WHERE w.code = 'ELEC-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website_market wm
                    WHERE wm.website_id = w.id AND wm.market_id = m.id);

INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
SELECT wm.id, wm.default_currency, true, true
  FROM website_market wm
  JOIN website w ON w.id = wm.website_id
 WHERE w.code = 'ELEC-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website_market_currency c
                    WHERE c.website_market_id = wm.id AND c.currency = wm.default_currency);

INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
SELECT wm.id, 'en-IN', true, true
  FROM website_market wm
  JOIN website w ON w.id = wm.website_id
 WHERE w.code = 'ELEC-IN-WEB'
   AND NOT EXISTS (SELECT 1 FROM website_market_language l
                    WHERE l.website_market_id = wm.id AND l.locale = 'en-IN');


COMMIT;
