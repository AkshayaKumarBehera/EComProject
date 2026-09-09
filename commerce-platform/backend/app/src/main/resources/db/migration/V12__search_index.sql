-- ============================================================================
-- The search index, as a table.
--
-- Search is a port with two implementations ahead of it: this one, and
-- Elasticsearch when the catalogue and the cloud decision justify it. The
-- expensive, hard-to-change part of a search system is not the engine — it is
-- the document schema and the pipeline that keeps it true. Both are settled
-- here, so the later swap writes one adapter instead of a design.
--
-- `document` therefore holds the whole search document in exactly the shape an
-- Elasticsearch index would: nested attributes, category ancestors, swatches,
-- the analysed text. The promoted columns beside it are what PostgreSQL needs
-- to filter and sort efficiently, and they are derived from the document rather
-- than being a second source of truth.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS btree_gin;

CREATE TABLE search_document (
    product_id   UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    store_id     UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,

    -- Denormalised so a result page is one table scan. A listing that joined
    -- eight tables per tile is the thing this replaces.
    code         VARCHAR(80)  NOT NULL,
    name         VARCHAR(400) NOT NULL,
    brand        VARCHAR(200),
    image_url    VARCHAR(600),

    document     JSONB NOT NULL,

    -- Promoted for filtering and sorting. NULL price means unsellable, and such
    -- a row is never indexed at all — a product nobody can buy must not appear.
    price_from   NUMERIC(19,4) NOT NULL,
    price_to     NUMERIC(19,4) NOT NULL,
    highest_mrp  NUMERIC(19,4),
    rating       NUMERIC(2,1),
    review_count INTEGER NOT NULL DEFAULT 0,
    in_stock     BOOLEAN NOT NULL DEFAULT FALSE,
    product_created_at TIMESTAMPTZ NOT NULL,

    -- Two text strategies, because Indian fashion vocabulary needs both.
    -- tsvector matches words; trigram similarity catches the spellings that are
    -- not words at all — chikankari has half a dozen common transliterations,
    -- and kurti/kurta/kurthi are used interchangeably.
    text_search  TSVECTOR NOT NULL,
    text_fuzzy   TEXT NOT NULL,

    indexed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (product_id, store_id)
);

COMMENT ON TABLE search_document IS
    'A read model rebuilt from the outbox. Never written by hand and safe to '
    'drop and rebuild — which is exactly what makes it replaceable by an '
    'external engine.';

COMMENT ON COLUMN search_document.document IS
    'The search document in Elasticsearch shape. The engine swap maps this '
    'straight across; the promoted columns beside it are a PostgreSQL detail.';

CREATE INDEX idx_search_text    ON search_document USING GIN (text_search);
CREATE INDEX idx_search_fuzzy   ON search_document USING GIN (text_fuzzy gin_trgm_ops);
-- jsonb_path_ops is smaller and faster than the default for the only operator
-- attribute filtering uses, which is containment.
CREATE INDEX idx_search_doc     ON search_document USING GIN (document jsonb_path_ops);
CREATE INDEX idx_search_price   ON search_document (store_id, price_from);
CREATE INDEX idx_search_newest  ON search_document (store_id, product_created_at DESC);
CREATE INDEX idx_search_rating  ON search_document (store_id, rating DESC NULLS LAST);

-- ---------------------------------------------------------------- backfill
-- The index is a projection, so it needs a way to be rebuilt from nothing:
-- seed data is written by SQL that bypasses the services and therefore emits no
-- events, and a new engine starts empty. This queue is how a full rebuild is
-- driven without loading the whole catalogue into memory.
CREATE TABLE search_reindex_queue (
    product_id  UUID NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    queued_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    attempts    INTEGER NOT NULL DEFAULT 0,
    last_error  VARCHAR(1000),
    PRIMARY KEY (product_id)
);

CREATE INDEX idx_search_reindex_queued ON search_reindex_queue (queued_at);
