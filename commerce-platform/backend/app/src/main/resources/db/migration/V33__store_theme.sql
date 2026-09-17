-- V33 — Which visual identity a store's storefront renders.
--
-- The storefront ships every theme in one bundle and selects one at runtime by
-- setting data-theme on <html> (see storefront/src/theme/theme.scss, which was
-- built for exactly this). What was missing was anywhere for the server to say
-- which one, so the switch had no input. This column is that input.
--
-- A code, not a colour or a stylesheet URL: the tokens live in the storefront
-- where the components that consume them live, and a database that held hex
-- values would be a second, competing source of design truth.
--
-- Defaulted rather than nullable so every existing store keeps rendering the
-- theme it renders today, and so the storefront never has to decide what an
-- absent theme means.
ALTER TABLE store
    ADD COLUMN theme_code VARCHAR(40) NOT NULL DEFAULT 'kala';

COMMENT ON COLUMN store.theme_code IS
    'Storefront theme token set; must match a theme/<code>/tokens.scss in the storefront bundle.';
