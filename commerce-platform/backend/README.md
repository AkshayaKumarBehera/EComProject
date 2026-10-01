# Commerce Platform — Wave 1 complete · Wave 2 foundations

Multi-store, multi-market Indian fashion commerce platform. Modular monolith on
Spring Boot 3.3 / Java 21.

## Status: builds and tests green

| | |
|---|---|
| Modules | `shared`, `catalog`, `pricing`, `inventory`, `billing`, `sales`, `identity`, `notification`, `payment`, `app` |
| Schema | Flyway `V1`–`V8` — **132 tables**, applied to real PostgreSQL 16 |
| Tests | **192 passing** — see breakdown below |
| Integration tests | Real PostgreSQL via Testcontainers; no H2, no mocked repositories |

| Suite | Tests | Covers |
|---|---:|---|
| `MoneyTest` | 6 | currency arithmetic, negative guards |
| `StoreContextHolderTest` | 3 | ThreadLocal set/clear |
| `ModuleBoundaryTest` | 5 | ArchUnit module boundaries |
| `PriceResolutionIT` | 7 | specificity, segments, quantity breaks, date windows, MRP |
| `PriceRangeIT` | 7 | "from ₹X" style rollup |
| `GstThresholdIT` | 5 | GST across the ₹1,000 apparel threshold |
| `InventoryConcurrencyIT` | 4 | reservation under real contention |
| `CategoryDagIT` | 7 | DAG traversal, cycle rejection, diamond dedup |
| `AttributeTemplateIT` | 10 | inherited templates, type/option/cardinality validation |
| `MediaAndReferencesIT` | 9 | rendition fallback, variant galleries, references |
| `StorePublishingIT` | 4 | per-store visibility isolation |
| `InvoiceNumberingIT` | 6 | GST invoice series: sequential, gap-free, per registration |
| `OutboxIT` | 7 | transactional outbox atomicity and retry backoff |
| `OrderPlacementIT` | 13 | cart calculation, order snapshot, consignment GST treatment |
| `DeliveryAndCodIT` | 12 | free-shipping ladder, COD surcharge and value cap |
| `AuthenticationIT` | 16 | OTP lifecycle, refresh rotation, replay detection |
| `AccountIT` | 16 | forgot-password, profile, address-book ownership |
| `StorefrontApiIT` | 10 | HTTP layer through the real filter chain: auth, problem+json, guest checkout |
| `FulfilmentProcessIT` | 13 | outbox dispatch and retry, state machine, webhook idempotency |
| `PaymentLedgerIT` | 13 | append-only ledger, refund limits, cart→order→payment→fulfilment |
| `RazorpayWebhookIT` | 9 | signature verification, redelivery, ledger attribution |
| `RazorpayUnitTest` | 10 | paise conversion, HMAC signatures (no database) |

### Behaviours proven, not just exercised

Some rules here are load-bearing enough that a passing test is weak evidence, so
each was checked by deliberately breaking the implementation and confirming the
suite goes red — one mutation at a time, so the signal is unambiguous:

| Rule | Broken by | Result |
|---|---|---|
| Module boundaries | importing a `pricing` internal from `catalog` | ArchUnit fails the build |
| No overselling | removing the availability guard from `tryReserve` | 20 threads reserve 20 units of a 5-unit stock |
| Category stays acyclic | removing the descendant check in `addParent` | both cycle tests fail, the other 5 still pass |
| Per-store isolation | neutralising the `storeId` predicate | the cross-store leak test fails |
| Outbox atomicity | `MANDATORY` → `REQUIRES_NEW` on `OutboxWriter` | the event survives a rolled-back transaction; 2 tests fail |
| Invoice numbers never burn | `REQUIRED` → `REQUIRES_NEW` on numbering | a rollback skips a number, leaving a GST series gap; 2 tests fail |
| GST follows the dispatch origin | hard-coding `INTRA_STATE` in `Consignment.assignTax` | the inter-state shipment is taxed wrongly; test fails |
| Delivery re-prices on every change | caching the previous delivery cost | 5 tests fail, incl. free shipping given away below the threshold |
| Security state survives rejection | `REQUIRES_NEW` → `@Transactional` on `SecurityStateWriter` | OTP attempt cap counts nothing and replay revocation is undone; 2 tests fail |
| `/account/**` requires a token | `.authenticated()` → `.permitAll()` | the filter-chain test fails (asserts `WWW-Authenticate`, not just 401) |
| A redelivered webhook is a duplicate | removing the inbox key check | the same event advances the process twice |
| Refunds cannot exceed the capture | removing the refundable-amount check | an over-refund is accepted; test fails |
| Webhook signatures are verified | removing the HMAC check | 3 tests fail, incl. an unsigned callback moving money |

### Schema equivalence, checked rather than assumed

`sql/migration-phase4-target-schema.sql` (the design document) and `V1 + V2` (the
Flyway migrations) are applied to two separate PostgreSQL containers and their
`information_schema` catalogs diffed — **1041 columns and 270 indexes, identical**. The design document cannot silently drift from what deploys;
this check caught V3 and V4 missing from it.

Integration-test fixtures insert **real parent rows** (`TestFixtures`) rather
than fabricated UUIDs, so the tests run against the same foreign keys the
production schema enforces.

### Design notes worth knowing

- **Categories are a DAG, not a tree.** "Kurtas" legitimately hangs under both
  "Ethnic Wear" and "Festive Shop". Traversal uses a recursive CTE with `UNION`
  (not `UNION ALL`) so diamonds deduplicate; cycles are rejected at write time.
- **Attribute templates inherit through the DAG.** Declaring `country_of_origin`
  mandatory once on the root binds every descendant. Where two ancestors
  disagree, mandatory wins.
- **The price range resolves per variant** rather than running `MIN()` over
  `price_row`. The cheapest row is often not the cheapest *resolvable* price —
  segment-targeted and out-of-window rows would otherwise advertise a price no
  customer can be charged.
- **Composition happens in `app`**, not by giving `catalog` a dependency on
  `pricing`. `ProductDetailController` is the only place that knows both.
- **Two value thresholds, deliberately opposite.** The ₹1,000 GST boundary is
  *exclusive* — an item at exactly ₹1,000 takes the lower rate, because that is
  what the statute says. A free-shipping threshold is *inclusive* — "₹999 and
  above" includes ₹999, because that is what the marketing promises. Encoding
  both the same way breaks one of them.
- **Order numbers use a sequence; invoice numbers use a counter row.** A gap in
  order numbers from an abandoned checkout is harmless. A gap in a GST invoice
  series is not.
- **Transaction propagation is stated explicitly, never defaulted.** Invoice
  numbers must roll back with their order; OTP failure counts and replay
  revocation must *survive* the rejection that triggered them. Same mechanism,
  opposite requirements — see `SecurityStateWriter`.
- **The payment ledger is append-only and its status is derived.** Nothing
  writes `payment_transaction.status` directly — it is recomputed from the
  entries on every append. A status that can be set independently eventually
  disagrees with the entries beneath it, and then nobody can say what happened
  to a customer's money.
- **The gateway port exists before any provider does.** `PaymentGateway` has one
  stub implementation today; the real adapter replaces it via
  `@ConditionalOnMissingBean` without touching checkout, refunds or
  reconciliation. The stub honours idempotency keys for real, so a double-charge
  bug cannot pass the tests.
- **Razorpay authorises in the browser, not on the server**, so
  `authorize()` returns `REVIEW` and the webhook is what moves the ledger. See
  [RAZORPAY-SETUP.md](RAZORPAY-SETUP.md).
- **Phone-OTP is the primary login**, email/password secondary. Every auth
  endpoint responds identically for known and unknown identifiers, so none of
  them can be used to discover who shops here.

## Build

```bash
./gradlew build          # no local Gradle install needed — wrapper included
./gradlew :app:test      # architecture rules
./gradlew :app:bootRun   # needs PostgreSQL (see below)
```

Requires **JDK 21**. Everything else the wrapper fetches.

## Running against a database

The app is `ddl-auto: validate` — Flyway owns the schema, Hibernate only checks
it matches. Point it at an empty PostgreSQL 16 database and Flyway builds all
130 tables on first start:

```bash
docker run -d --name commerce-db -p 5432:5432 \
  -e POSTGRES_DB=commerce -e POSTGRES_USER=commerce -e POSTGRES_PASSWORD=commerce \
  postgres:16
./gradlew :app:bootRun
```

Then load the seed data:

```bash
../../sql/run-seed.sh commerce
```

The seeds live in `../../sql/`, organised per store and then by what each file
configures; `run-seed.sh` holds the load order, which is not the same as
alphabetical. It expects a freshly migrated, unseeded database and refuses to
run against one that already has products — the set is not re-runnable. See
[`sql/README.md`](../../sql/README.md), which also records what does not load
yet and why.

### Verified end to end

Against **PostgreSQL 16.11** in Docker:

| Check | Result |
|---|---|
| Flyway migrates from an empty schema | ✅ `V1` then `V2` apply clean |
| Tables created | **130** (+ `flyway_schema_history`) |
| Target-schema document ≡ `V1 + V2` | ✅ catalogs diffed, 1008 columns identical |
| Constraints | 123 PK · 211 FK · 772 CHECK · 49 UNIQUE · 239 indexes |
| Hibernate `ddl-auto: validate` against the schema | ✅ entities match |
| App boots and serves | ✅ `/actuator/health` → `UP` |
| Seed data loads from empty | ✅ all 3 files, 331 rows |
| Missing `X-Store` header rejected | ✅ request fails rather than leaking cross-store data |
| Error contract | ✅ RFC 9457 `problem+json`, matches the OpenAPI spec |

## Module structure

```
shared/     StoreContext · Money · BaseEntity · RFC 9457 errors · StoreDirectory
            outbox/ (domain · persistence · OutboxWriter)          (depends on nothing)
catalog/    products, variants, categories, attributes, media, publishing
pricing/    price resolution, "from ₹X" ranges, GST calculation
inventory/  stock levels, reservations, TTL sweeper
billing/    legal entities, GST registrations, invoice numbering
app/        Spring Boot entry point · Flyway migrations · storefront composition
```

**The rule that matters:** a module may only be reached through its `api` package.
`domain`, `persistence` and `web` are internal. `ModuleBoundaryTest` enforces this,
and it has been verified to fail the build when violated — which is what keeps a
later extraction to a service mechanical rather than archaeological.

## Conventions established here

- **UUID primary keys**, `created_at` / `updated_at` / `row_version` on every mutable table (`BaseEntity`)
- **Money is `BigDecimal` + `Currency`** — never `double`; `atLeastZero()` guards the
  "a discount must never drive a total negative" rule from the promotion scenario suite
- **`StoreContext` is mandatory** — resolved from `X-Store` by a filter, cleared in a
  `finally` so it cannot leak across pooled threads. A forgotten store scope is a
  cross-brand data leak, not a cosmetic bug.
- **No interface-per-service ceremony.** The inventory found 91% of SAP's service
  interfaces had exactly one implementation; an interface appears here only when it
  is a genuine cross-module contract.
- **Controllers return DTOs from `api`, never JPA entities** — enforced by ArchUnit.

## Next

Wave 2 continues with the order and cart model, then checkout in Wave 3. The
schema foundations for markets, legal entities, GST registrations and the outbox
are in place; the sourcing engine follows in Wave 4.

Design background: `../migration-multicountry-multistore-architecture.md` and
`../migration-open-decisions-recommendations.md`.
