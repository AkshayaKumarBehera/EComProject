-- V34 — Make a store reachable by URL.
--
-- The storefront has always routed on a first path segment (/in/c/kurtas), but
-- the segment resolved to a hard-coded array in the frontend and the resolver
-- was never called, so every URL bound the same store. This column is what the
-- segment actually names.
--
-- On `store` and not on `market`: `market` already carries url_prefix, but a
-- market is a geography — it has a country and a tax regime — and the axis this
-- has to serve is the vertical. An electronics store and an apparel store can
-- both trade in India, so they cannot be told apart by market. `market` is left
-- alone for the dimension it actually models.
ALTER TABLE store
    ADD COLUMN url_path   VARCHAR(40),
    ADD COLUMN is_default BOOLEAN NOT NULL DEFAULT false;

-- Derived from the code rather than invented, so the backfill is predictable
-- and every existing store becomes addressable. Operators can rename a path
-- afterwards; it is ordinary configuration.
UPDATE store SET url_path = lower(code) WHERE url_path IS NULL;

-- Two stores cannot answer to the same URL. Partial, because a store that is
-- not reachable by URL at all is legitimate — a marketplace-only or
-- call-centre store has no storefront of its own.
CREATE UNIQUE INDEX uq_store_url_path ON store (url_path) WHERE url_path IS NOT NULL;

-- The store a bare "/" resolves to. Exactly one, enforced rather than
-- conventional: zero default stores makes the root URL unanswerable, and two
-- makes it a coin toss that changes with row order.
UPDATE store SET is_default = true
 WHERE id = (SELECT id FROM store WHERE active ORDER BY code LIMIT 1);

CREATE UNIQUE INDEX uq_store_default ON store (is_default) WHERE is_default;

COMMENT ON COLUMN store.url_path IS
    'First path segment that selects this store (/electronics/...); NULL means not reachable by URL.';
COMMENT ON COLUMN store.is_default IS
    'The store a bare "/" resolves to. At most one, by partial unique index.';
