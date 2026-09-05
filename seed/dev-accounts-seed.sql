-- ============================================================================
-- Local dev accounts: one shopper who can sign in and place an order, one
-- admin who can see every order placed in the store.
--
-- The admin (admin@kala.dev) is normally created by StaffBootstrap on first
-- boot (COMMERCE_STAFF_EMAIL/COMMERCE_STAFF_PASSWORD) rather than by this
-- file — it only runs once, against an empty staff_user table, so it is not
-- reproduced here. This file adds the customer side, which has no such
-- bootstrap.
--
-- Password hashes are BCrypt, generated with:
--   htpasswd -bnBC 10 "" '<password>'
-- Login is POST /auth/login {email, password} — see AuthController.
-- ============================================================================

INSERT INTO customer (email, password_hash, customer_type, status,
                       first_name, last_name, email_verified, registered_store_id)
SELECT 'shopper@kala.dev',
       '$2y$10$nxY/4303miiWnHfcDdtpTeOTk8KmI4btetLL.VxmGYPAgdDhyXlIK', -- Shopper123!
       'REGISTERED', 'ACTIVE', 'Priya', 'Sharma', true,
       (SELECT id FROM store WHERE code = 'IN-WEB')
WHERE NOT EXISTS (SELECT 1 FROM customer WHERE lower(email) = 'shopper@kala.dev');
