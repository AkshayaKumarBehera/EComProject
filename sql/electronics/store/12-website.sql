-- Electronics: the website and its domain
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- -------------------------------------------------------------- 6. website
INSERT INTO website (store_id, code, name, domain, base_url, country, status,
                     default_locale, default_currency, timezone, website_type)
SELECT s.id, 'ELEC-IN-WEB', 'Kalā Electronics', 'electronics.localhost',
       'http://electronics.localhost', 'IN', 'ACTIVE', 'en-IN', 'INR',
       'Asia/Kolkata', 'STOREFRONT'
  FROM store s
 WHERE s.code = 'IN-ELEC'
   AND NOT EXISTS (SELECT 1 FROM website w WHERE w.code = 'ELEC-IN-WEB');

-- theme_code is left NULL on purpose: the website inherits its store's
-- 'electronics' theme. Set it in the Backoffice to watch the override work —
-- and to confirm that an inheriting site follows when the store is rethemed
-- while one with its own theme does not.

-- --------------------------------------- 6b. free the shared development host
-- Two stores on one hostname, told apart by the URL path — /us/apparel and
-- /us/electronics — only works if no website claims that hostname.
--
-- The resolver takes the host as authoritative and treats X-Store as a
-- constraint: a request whose host resolves one store while its header names
-- another is refused rather than quietly reinterpreted. That rule is right and
-- stays. But while the apparel website owned bare `localhost`, every request
-- from the dev storefront resolved to it, and the electronics store was
-- unreachable by path — 400 context.store_mismatch, every time.
--
-- So the apparel site moves to its own hostname. Each site keeps a real domain
-- and host-based resolution still works for both; what no longer happens is one
-- of them owning the address they share.
UPDATE website
   SET domain = 'apparel.localhost', base_url = 'http://apparel.localhost'
 WHERE code = 'KALA-IN-WEB' AND domain = 'localhost';

UPDATE website_domain SET domain = 'apparel.localhost' WHERE domain = 'localhost';

-- Host resolution is cached per host, and that cache is evicted by the admin
-- write path rather than by SQL. Restart the application after running this, or
-- the old localhost -> apparel mapping answers until it expires.


COMMIT;
