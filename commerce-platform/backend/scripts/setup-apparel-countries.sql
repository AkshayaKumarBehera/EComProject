-- Idempotent baseline commerce setup for the shared `apparel` storefront.
-- Run after the Apparel store and its Website have been created. Existing
-- India/UAE rows are preserved; every other supported country market is added
-- and assigned to each Website belonging to the `apparel` storefront.

BEGIN;

INSERT INTO currency (code) VALUES
    ('INR'), ('USD'), ('AED'), ('GBP'), ('EUR'), ('CAD'), ('SGD'), ('AUD')
ON CONFLICT (code) DO NOTHING;

INSERT INTO locale (code, name) VALUES
    ('en-IN', 'English (India)'),
    ('en-US', 'English (United States)'),
    ('en-AE', 'English (United Arab Emirates)'),
    ('en-GB', 'English (United Kingdom)'),
    ('de-DE', 'German (Germany)'),
    ('en-CA', 'English (Canada)'),
    ('en-SG', 'English (Singapore)'),
    ('en-AU', 'English (Australia)'),
    ('fr-FR', 'French (France)')
ON CONFLICT (code) DO NOTHING;

-- Normalize the two original markets as well. They were created before
-- WebsiteMarket overrides and otherwise inherit every Website currency and
-- locale (for example, India can incorrectly retain AUD and de-DE).
UPDATE market
SET default_currency = CASE country WHEN 'IN' THEN 'INR' ELSE 'AED' END,
    default_locale = CASE country WHEN 'IN' THEN 'en-IN' ELSE 'en-AE' END,
    url_prefix = lower(country),
    updated_at = now()
WHERE country IN ('IN', 'AE');

-- Storefront routes use ISO country codes: /in/apparel, /us/apparel,
-- /gb/apparel, and so on. UK remains the internal market code but its country
-- and URL prefix are both GB.
INSERT INTO market
    (code, name, country, default_currency, default_locale, tax_regime,
     url_prefix, active, status, timezone)
VALUES
    ('US', 'United States', 'US', 'USD', 'en-US', 'NONE', 'us', true, 'ACTIVE', 'America/New_York'),
    ('UK', 'United Kingdom', 'GB', 'GBP', 'en-GB', 'NONE', 'gb', true, 'ACTIVE', 'Europe/London'),
    ('DE', 'Germany', 'DE', 'EUR', 'de-DE', 'NONE', 'de', true, 'ACTIVE', 'Europe/Berlin'),
    ('CA', 'Canada', 'CA', 'CAD', 'en-CA', 'NONE', 'ca', true, 'ACTIVE', 'America/Toronto'),
    ('SG', 'Singapore', 'SG', 'SGD', 'en-SG', 'NONE', 'sg', true, 'ACTIVE', 'Asia/Singapore'),
    ('AU', 'Australia', 'AU', 'AUD', 'en-AU', 'NONE', 'au', true, 'ACTIVE', 'Australia/Sydney'),
    ('FR', 'France', 'FR', 'EUR', 'fr-FR', 'NONE', 'fr', true, 'ACTIVE', 'Europe/Paris')
ON CONFLICT (code) DO UPDATE SET
    name = EXCLUDED.name,
    country = EXCLUDED.country,
    default_currency = EXCLUDED.default_currency,
    default_locale = EXCLUDED.default_locale,
    url_prefix = EXCLUDED.url_prefix,
    active = true,
    status = 'ACTIVE',
    timezone = EXCLUDED.timezone,
    updated_at = now();

INSERT INTO market_country (market_id, country_code, is_default)
SELECT m.id, v.country_code, true
FROM (VALUES
    ('US', 'US'), ('UK', 'GB'), ('DE', 'DE'), ('CA', 'CA'),
    ('SG', 'SG'), ('AU', 'AU'), ('FR', 'FR')
) v(market_code, country_code)
JOIN market m ON m.code = v.market_code
ON CONFLICT (market_id, country_code) DO UPDATE SET is_default = true;

-- Make each currency and locale available at both parent levels so market
-- overrides remain valid subsets of the Store and Website configuration.
INSERT INTO store_currency (store_id, currency)
SELECT s.id, v.currency
FROM store s
CROSS JOIN (VALUES
    ('INR'), ('AED'), ('USD'), ('GBP'), ('EUR'), ('CAD'), ('SGD'), ('AUD')
) v(currency)
WHERE s.url_path = 'apparel'
ON CONFLICT DO NOTHING;

INSERT INTO store_locale (store_id, locale, position)
SELECT s.id, v.locale, v.position
FROM store s
CROSS JOIN (VALUES
    ('en-IN', 10), ('en-AE', 20), ('en-US', 30), ('en-GB', 40),
    ('de-DE', 50), ('en-CA', 60), ('en-SG', 70), ('en-AU', 80),
    ('fr-FR', 90)
) v(locale, position)
WHERE s.url_path = 'apparel'
ON CONFLICT DO NOTHING;

INSERT INTO website_currency (website_id, currency, enabled, is_default)
SELECT w.id, v.currency, true, false
FROM website w JOIN store s ON s.id = w.store_id
CROSS JOIN (VALUES
    ('INR'), ('AED'), ('USD'), ('GBP'), ('EUR'), ('CAD'), ('SGD'), ('AUD')
) v(currency)
WHERE s.url_path = 'apparel'
ON CONFLICT (website_id, currency) DO UPDATE SET enabled = true;

INSERT INTO website_language (website_id, locale, enabled, is_default)
SELECT w.id, v.locale, true, false
FROM website w JOIN store s ON s.id = w.store_id
CROSS JOIN (VALUES
    ('en-IN'), ('en-AE'), ('en-US'), ('en-GB'), ('de-DE'), ('en-CA'),
    ('en-SG'), ('en-AU'), ('fr-FR')
) v(locale)
WHERE s.url_path = 'apparel'
ON CONFLICT (website_id, locale) DO UPDATE SET enabled = true;

INSERT INTO website_market
    (website_id, market_id, status, is_default, default_currency, default_locale)
SELECT w.id, m.id, 'ACTIVE', false, m.default_currency, m.default_locale
FROM website w
JOIN store s ON s.id = w.store_id AND s.url_path = 'apparel'
JOIN market m ON m.country IN ('IN', 'AE', 'US', 'GB', 'DE', 'CA', 'SG', 'AU', 'FR')
ON CONFLICT (website_id, market_id) DO UPDATE SET
    status = 'ACTIVE',
    default_currency = EXCLUDED.default_currency,
    default_locale = EXCLUDED.default_locale,
    updated_at = now();

INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
SELECT wm.id, m.default_currency, true, true
FROM website_market wm
JOIN website w ON w.id = wm.website_id
JOIN store s ON s.id = w.store_id AND s.url_path = 'apparel'
JOIN market m ON m.id = wm.market_id
WHERE m.country IN ('IN', 'AE', 'US', 'GB', 'DE', 'CA', 'SG', 'AU', 'FR')
ON CONFLICT (website_market_id, currency) DO UPDATE SET enabled = true, is_default = true;

INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
SELECT wm.id, m.default_locale, true, true
FROM website_market wm
JOIN website w ON w.id = wm.website_id
JOIN store s ON s.id = w.store_id AND s.url_path = 'apparel'
JOIN market m ON m.id = wm.market_id
WHERE m.country IN ('IN', 'AE', 'US', 'GB', 'DE', 'CA', 'SG', 'AU', 'FR')
ON CONFLICT (website_market_id, locale) DO UPDATE SET enabled = true, is_default = true;

COMMIT;
