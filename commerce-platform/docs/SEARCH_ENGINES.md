# Search engines: PostgreSQL, OpenSearch, Elasticsearch

Product search (`/storefront/v1/search`, typeahead, category browse and OCC
product search) runs on one of three engines. They sit behind the same
`ProductSearchService` port, and the integration tests check that all three
behave the same. Which one runs is a configuration setting, not a code change.

| Engine | Setting | When to use it |
|---|---|---|
| PostgreSQL | `COMMERCE_SEARCH_ENGINE=postgres` (default) | Up to tens of thousands of products. Nothing extra to run. |
| OpenSearch | `COMMERCE_SEARCH_ENGINE=opensearch` | Larger catalogues, or a managed service such as Amazon OpenSearch. Tested against 2.18. |
| Elasticsearch | `COMMERCE_SEARCH_ENGINE=elasticsearch` | The same, on Elastic. Tested against 8.17. |

## How it works

PostgreSQL always holds the search documents (`search_document`,
`search_price_projection`), whichever engine serves the queries. They are the
projection the index is built from.

```
product / price / stock event ─▶ search_reindex_queue ─▶ indexing pass (every 5 s)
                                                          │
                                         PostgreSQL rows ◀┤
                                                          └▶ cluster _bulk   (OpenSearch/Elasticsearch only)
```

- **Indexing:** when a cluster is selected, each indexing pass writes to the
  cluster as well, in one `_bulk` request per batch. If the cluster refuses
  the write, the whole pass rolls back and the products stay queued, so
  PostgreSQL never gets ahead of the cluster and nothing is silently dropped.
- **Queries:** a query goes to the cluster. Live prices and facet labels are
  resolved by the same shared code for every engine (`HitPricing`,
  `FacetLabels`), so switching engine can't change a price or a label.
- **Market withdrawals** (`product_market.available = false`) are read live
  from PostgreSQL at query time on every engine. A withdrawal never waits for
  a reindex.
- **Cluster down:** search answers **503 `search.unavailable`**. It never
  answers with an empty result, which would tell every shopper the shop
  doesn't sell what they searched for.
- **Switching back to PostgreSQL** is a restart with
  `COMMERCE_SEARCH_ENGINE=postgres`; its documents are always current.

### The cluster index

One index, `commerce-products-v1` by default, holds every store's documents,
one per product per store (id `storeId:productId`). The mapping is
`search/src/main/resources/search/engine-index.json`, and its syntax is valid
for both OpenSearch and Elasticsearch. Besides PostgreSQL's fields, it
indexes:

| Field | Why |
|---|---|
| `marketPrices` (nested) | per-market price range, so price filters and price sorting apply to the shopper's market |
| `discountPercent` | computed once, so "20% off or more" needs no per-query script |
| `categoryLabels`, `collectionLabels` | `code` + `name`, so a facet value carries its own label |
| `attributeKeys` | which attributes a product has, so the facet rail knows what to offer |
| `phrases` (nested) | typeahead candidates (name, brand, category names), counted per product |

How PostgreSQL clauses map onto the cluster is documented on `EngineQueries`.

### Creating and filling the index

When the application starts with a cluster selected, it creates the index if
it doesn't exist, then queues the whole catalogue to fill it. If the cluster
is down at startup, the application still starts, retries every minute, and
fills the index once the cluster answers. Search answers 503 until then.

For a full rebuild at any other time, use the Backoffice reindex endpoint
(`POST /admin/v1/search/reindex`). To rebuild from scratch with a changed
mapping, point `COMMERCE_SEARCH_INDEX` at a new name (for example
`commerce-products-v2`). The new index is created and filled; delete the old
one afterwards.

## Keeping the index current when markets change

Each document carries per-market prices, computed from the store's active
websites, active markets, each market's default country and enabled
currencies. None of those changes is a product event. Every 30 seconds the
search module fingerprints that configuration for each store
(`search_store_context`, V68). If a store's fingerprint has changed, it queues
that store's products. This catches the Backoffice, migrations and hand-run
SQL alike. It applies to every engine, PostgreSQL included.

| Setting | Default |
|---|---|
| `commerce.search.context-check-interval` | `30000` ms |
| `commerce.search.reindex-interval` | `5000` ms |

## Configuration

| Variable | Default | Meaning |
|---|---|---|
| `COMMERCE_SEARCH_ENGINE` | `postgres` | `postgres`, `opensearch` or `elasticsearch`. Anything else stops startup. |
| `EXTERNAL_APIS_SEARCH_REAL_BASE_URL` | `http://localhost:9200` | The cluster URL. Use https for a real cluster. |
| `EXTERNAL_APIS_SEARCH_MODE` | `REAL` | There is no mock of a search engine, so this stays REAL even where other integrations are mocked. |
| `COMMERCE_SEARCH_INDEX` | `commerce-products-v1` | Index name. |
| `COMMERCE_SEARCH_USERNAME` / `COMMERCE_SEARCH_PASSWORD` | – | Basic auth. |
| `COMMERCE_SEARCH_API_KEY` | – | `Authorization: ApiKey …` (Elasticsearch, Elastic Cloud). Takes precedence over basic auth. |
| `COMMERCE_SEARCH_SHARDS` / `COMMERCE_SEARCH_REPLICAS` | `1` / `1` | Set replicas to `0` on a single development node. |
| `COMMERCE_SEARCH_CONNECT_TIMEOUT` / `COMMERCE_SEARCH_READ_TIMEOUT` | `2s` / `5s` | |

Credentials are never logged. Like every outbound call, cluster calls go
through `ResilientHttpExecutor`, with the `search` circuit breaker, retry and
bulkhead in `application.yml`. Each call is logged on one line with no request
body, no response body and no headers. Every cluster call is idempotent
(reads, writes by document id, deletes), so retrying is safe.

The adapter uses the cluster's REST API directly rather than a vendor client
library. The two vendors' Java clients are incompatible with each other, and
either would bring its own HTTP stack, bypassing the platform's resilience
layer.

## Running a cluster locally

```bash
cd commerce-platform/backend
docker compose --profile opensearch up -d opensearch        # or: --profile elasticsearch up -d elasticsearch

COMMERCE_SEARCH_ENGINE=opensearch COMMERCE_SEARCH_REPLICAS=0 ./gradlew :app:bootRun
```

Both clusters listen on 9200, so run one at a time. Security is disabled in
the compose services because they're for a laptop only.

## Tests

| Suite | Engine | How it runs |
|---|---|---|
| `ProductSearchIT`, `MarketSearchIT` | PostgreSQL | default build |
| `OpenSearchProductSearchIT`, `OpenSearchMarketSearchIT` | OpenSearch 2.18 | `./gradlew :app:test -PsearchEngines` |
| `ElasticsearchProductSearchIT`, `ElasticsearchMarketSearchIT` | Elasticsearch 8.17 | `./gradlew :app:test -PsearchEngines` |
| `SearchEngineUnavailableIT` | cluster down | default build |
| `StoreContextReindexIT` | market changes | default build |

The engine suites are the PostgreSQL suites, subclassed and unchanged, so a
behaviour difference between engines fails a test. They start real nodes
through Testcontainers (each image is over a gigabyte), so they're excluded
from the default build and run in CI's own `search-engines` job.

## What the engines do differently

- **Relevance order:** with search text and the default sort, PostgreSQL
  ranks by `ts_rank` and then trigram closeness; the cluster ranks by its own
  score. Both return the same set of results, but the order among equally good
  matches can differ. Every other sort is identical.
- **Typos:** PostgreSQL accepts a match when trigram similarity is at least
  0.3. The cluster allows edits by word length (`fuzziness: AUTO:6,9`): none
  under six letters, one from six, two from nine. This was tuned to return
  the same products as PostgreSQL on this catalogue. Plain `AUTO` made "kurta"
  also find "kurti", which PostgreSQL does not. Neither engine finds "kurta"
  from "krta".
- **"Did you mean"** (offered only when nothing was found) is more willing on
  the cluster. "krta" gets "Did you mean: Ivory cotton kurta" there and
  nothing on PostgreSQL, whose trigram threshold is 0.15.

Checked live on the dev catalogue: across ten storefront searches (both
stores; India, France, the US and the UK), the two engines returned identical
products, totals and facets. The "krta" suggestion above was the only
difference.
