-- The market configuration each store's search documents were last built for.
--
-- A document's per-market prices are computed from the store's active
-- websites, their active markets, each market's default country and its
-- enabled currencies. None of those writes is a product event, so changing
-- them used to leave the index as it was: a market activated after the last
-- rebuild had no prices in the index, and the storefront — which only shows
-- products priced for the shopper's market — found nothing at all.
--
-- The search module now fingerprints that configuration per store on a
-- schedule and queues the store's products when it changes. Fingerprinting
-- rather than hooking every write path, because those paths include the
-- Backoffice, migrations and hand-run SQL, and only the fingerprint sees all
-- of them. A store with no row here has never been checked, so the first pass
-- after this migration rebuilds every store once.

CREATE TABLE search_store_context (
    store_id     UUID         PRIMARY KEY REFERENCES store(id) ON DELETE CASCADE,
    fingerprint  VARCHAR(32)  NOT NULL,
    checked_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
