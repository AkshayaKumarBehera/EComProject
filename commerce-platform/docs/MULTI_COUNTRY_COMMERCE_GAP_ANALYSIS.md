# Multi-Country Commerce — Gap Analysis

Analysis phase deliverable (§40). No production code was changed to produce this.
Every statement below was verified against the running schema and the source tree
on 2026-09-17, not against prior documentation.

**Headline finding.** The platform is single-market by construction, not by
omission. `Store` is the only commercial scope that exists at runtime: 34 tables
carry a `store_id`, and the request-scoped context is
`StoreContext(storeCode, Locale, Currency)` — three fields, no website, no
market, no country, no channel, no catalog. Introducing `WebsiteMarket` is
therefore not an additive feature; it changes the scope key that pricing,
promotion, cart, order and content all resolve against.

---

## 1. Existing Store implementation

| | |
|---|---|
| Module | `backend/store` (depends only on `shared`) |
| Entity | `store.domain.Store` — code, name, locale, currency, country, timezone, return window, status, tax group (V5/V19), checkout group (V19), `theme_code` (V33), `url_path`/`is_default` (V34) |
| Read API | `store.api.StoreDirectory` — JDBC, read-only, returns `StoreRef` and `StoreProfile` |
| Write API | `store.api.StoreAdminService` + `app.admin.StoreOperationsService` (audited façade) |
| Lifecycle | DRAFT → ACTIVE → INACTIVE → ARCHIVED, with activation validation |

Store currently carries **both** SAP's BaseStore and BaseSite responsibilities.
It owns warehouses, currencies, locales, delivery countries, merchant accounts
and store locations — correctly, per §3 — but it *also* owns CMS pages, CMS
components, navigation nodes, promotions and all four search-tuning tables,
which §3 assigns to Website.

## 2. Existing Website implementation

| | |
|---|---|
| Table | `website`, `store_id NOT NULL` — strictly one store per website |
| Owns | domains (`website_domain`), languages, currencies, payment methods, delivery methods, product visibility (`product_website`) |
| Admin | `WebsiteAdminService`, `WebsiteDomainService`, `WebsiteLocalizationService`, `WebsiteCommerceMethodsService` |
| Backoffice | `website-details.page` with 11 tabs |

Website is **not an entry point**. Nothing resolves a website per request; it has
no representation in `StoreContext`, and no runtime code reads `website` at all
outside the admin surface. It is configuration hanging off a store.

## 3. Existing country model

**There is no `country` table.** Countries exist only as bare `VARCHAR(2)`
columns: `store.country`, `website.country`, `customer_order.ship_country`,
`bill_country`, plus two join tables `store_delivery_country` and
`store_billing_country`. There is no ISO reference data, no country entity, and
nothing to hang a `market_country` N:M relationship off (§2, §4).

## 4. Existing currency model

`currency(code, display_digits)` exists and is properly referenced by 14 tables.
Assignment exists at two levels: `store_currency` and `website_currency`, both
with `enabled`/`is_default`. **This is already a two-level inheritance chain with
no resolver** — nothing reads `website_currency` at runtime; `StoreContextFilter`
takes `store.default_currency` unconditionally.

## 5. Existing language model

`locale(code, name, active)`, referenced by 20 translation tables. Same shape as
currency: `store_locale` and `website_language` both exist, both carry
`enabled`/`is_default`, and again only the store-level default is read at
runtime. `StoreContextFilter.negotiateLocale` does honour `Accept-Language`, but
validates it against `store_locale` only.

## 6. Existing catalog context

**No `catalog` table and no `catalog_version` table exist.** This is the single
largest structural gap against §2, §4 and §15. The platform has one implicit
global catalogue; per-scope availability is expressed as two visibility join
tables:

- `product_store (product_id, store_id, visible, published_at)`
- `product_website (product_id, website_id, …)`

There is consequently nothing for `WEBSITE_MARKET.default_catalog_id` or
`default_catalog_version_id` to reference (§5). The Staged/Online versioning axis
the specification assumes has no equivalent.

## 7. Existing pricing context

`price_row` keys on `(variant_id | product_id | price_group_id, currency,
store_id, segment_id, min_qty, valid_from/to)`. Indexes are
`(variant_id, currency, store_id)` and equivalents.

**Pricing has no market or country dimension.** §16 requires a SKU to hold
different selling prices per market — `LINEN-BLUE-M` at ₹3,499 / $59 / £49.
Today the only way to express that is a separate store per market, which is
exactly what §1 forbids. `pricing` depends on `catalog`, and `catalog` depends on
`store`, so pricing cannot take a dependency on a market type without inverting
that chain (§39) — market must reach pricing as a UUID.

## 8. Existing inventory context

`warehouse` is the polymorphic inventory location (RETAIL_STORE,
DISTRIBUTION_CENTER, DARK_STORE, PARTNER_3PL, VENDOR), with fulfilment modes
from V27 and `store_warehouse (store_id, warehouse_id, priority)`. Sourcing is
store-scoped and priority-ordered.

§18's "WebsiteMarket may restrict the warehouse subset and set fulfilment
priority" has no representation. `store_warehouse.priority` is the only priority
that exists.

## 9. Existing cart context

`cart` carries `store_id`, `currency`, `locale` — and nothing else of commercial
scope. No `website_id`, no `market_id`, no `country`.

§24 is therefore unimplementable as specified without a schema change, and the
absence is load-bearing: there is currently no way to detect that a cart was
built under a different market, because the cart does not record which market it
was built under.

## 10. Existing checkout / order context

`customer_order` carries `store_id`, `currency`, `locale`, `ship_country`,
`organization_id`, `fulfilment_type`, `pickup_warehouse_id`.

No `website_id`, `market_id`, `channel_id`, or catalog context. §25 requires the
order to retain its resolved commercial context so history stays stable when
configuration changes; today market would have to be *inferred* from current
store configuration, which is precisely what §25 forbids.

## 11. Existing content context

`cms_page`, `cms_component`, `navigation_node` all key on `store_id`, with
`_translation` siblings keyed on `locale`. So content is already
store+language-scoped, but **not** website- or market-scoped (§22).

Separately: nothing serves or consumes these tables. The storefront home page is
static — `home.data.ts` documents this as a known gap. Market-specific content
(§22) has both a modelling gap and a missing read path.

## 12. Existing Angular storefront context/state

| | |
|---|---|
| State | `StoreContextService` — a `Market` signal; `storeCode`/`currency`/`locale` computed from it |
| Source | `GET /storefront/v1/store-context` (added this session), applied in an app initializer before first paint |
| Transport | `storeContextInterceptor` adds `X-Store` to every call |
| Routing | every route is prefixed `:market` — `/in/c/kurtas` |
| Theme | `ThemeService` stamps `data-theme` on `<html>` from `store.theme_code` |

The shape is closer to the target than the backend is: there is already a
single resolved-context object, fetched from the server, applied before render.
What it resolves *to* is a store, not a website+market.

## 13. Current database schema — scope keys

| Scope | Tables keyed on it |
|---|---|
| `store_id` | 34, including cart, customer_order, price_row, cms_page, cms_component, navigation_node, promotion_store, product_store, delivery_cost, search_* |
| `website_id` | 6 — website_domain, website_language, website_currency, website_payment_method, website_delivery_method, product_website |
| `market_id` | 0 |

`market` **does already exist** — `code, name, country, default_currency,
default_locale, tax_regime, url_prefix, active, row_version` — and is **empty and
referenced by nothing**. `store.market_code` exists and is NULL on every row.

Its shape differs from §5's `MARKET`: it has a single `country` column rather
than an N:M `market_country`, and it carries `url_prefix` and `tax_regime`, which
§31 would place elsewhere. It is a usable starting point but not a drop-in.

## 14. Module dependencies

```
shared   ← everything
store    → shared                                   (only)
catalog  → shared, store, media
pricing  → shared, catalog
inventory→ shared, catalog
promotion→ shared
sales    → shared, store, catalog, pricing, promotion, inventory, billing, payment
app      → every module
```

`store` depending only on `shared` is the key enabling fact: `Market` and
`WebsiteMarket` can live in `store` without introducing a cycle. It is also the
binding constraint — because `catalog → store`, the store module can **never**
take a dependency on catalog, pricing, inventory, payment or promotion.
`WebsiteMarket` must reference catalogs, warehouses, payment methods, delivery
methods and promotions **by UUID only** (§39).

`ModuleBoundaryTest.modules_expose_only_their_api_package` enforces this, but
its module list omits the five contract-only modules added earlier
(`crmloyalty`, `analytics`, `recommendation`, `marketplace`, `retail`).

---

## 15. Gaps, ranked by structural depth

| # | Gap | Spec | Depth |
|---|---|---|---|
| 1 | `StoreContext` is 3 fields; target `CommerceContext` is 9 | §11 | Touches `shared`, read by 9 files across 6 modules |
| 2 | No `catalog` / `catalog_version` entity at all | §2, §15 | New subsystem; blocks 2 WebsiteMarket FKs |
| 3 | Pricing has no market/country dimension | §16 | Schema + query change on the hottest read path |
| 4 | Cart records no website/market | §24 | Schema + the whole market-change flow |
| 5 | Order records no website/market/channel | §25 | Schema; historical-stability requirement |
| 6 | No `country` table; countries are bare varchars | §2, §4 | New reference data + N:M |
| 7 | No `WebsiteMarket` and no per-market config tables | §5 | 8 new tables |
| 8 | Website is not a request entry point; no `WebsiteResolver` | §10 | New resolution layer |
| 9 | No configuration inheritance resolver anywhere | §7, §8 | New; must land before overrides multiply |
| 10 | Content/promotion/search keyed to store, not website/market | §17, §22, §23 | 8 tables with live rows |
| 11 | No `brand_id` on store | §4 | Column + FK; `brand` table exists |
| 12 | `market` exists but shape mismatches and is unwired | §5 | Adapt or supersede |

## 16. Migration risks

**R1 — `StoreContext` is load-bearing and pervasive.** Widening it to
`CommerceContext` changes a record in `shared` that nine files across six modules
read. Mitigation: add fields with safe defaults and keep `storeCode`/`locale`/
`currency` accessors, so existing call sites compile unchanged; migrate readers
per phase rather than in one commit.

**R2 — `price_row` is the hottest read path.** Adding a market dimension changes
four indexes and every price lookup. A market-scoped price must fall back to the
store-scoped row or every existing price disappears at once. Mitigation:
nullable `market_id`, resolution prefers market-specific and falls back to
`market_id IS NULL`; backfill nothing.

**R3 — re-keying content and promotions from store to website/market touches
live rows** in 8 tables. Mitigation: defer to a later phase (§41 puts content in
Phase 4); introduce the new key as nullable alongside the old one and read
with fallback rather than migrating in place.

**R4 — activation deadlock (§35).** WebsiteMarket cannot activate without a
valid catalog; a catalog assignment screen that requires an active WebsiteMarket
would deadlock. Mitigation: readiness is a *report* that activation consults,
never a precondition on configuration writes.

**R5 — this session's `store.url_path` (V34) is partially superseded.** It
resolves *first path segment → store*. The target resolves *host → Website →
Market*. The two answer different questions and will conflict: `/apparel/` and
`www.myfashion.com` cannot both be the authority. Recommendation: keep
`url_path` for the single-store deployment case, but make `WebsiteResolver`
authoritative on host, with path-prefix resolution demoted to a fallback for
deployments that serve several stores from one host. This must be decided in
Phase 3, not left to collide.

**R6 — `IN-ELEC` exists in the dev database in DRAFT with no `url_path`.** It was
created in the previous task and is not yet reachable. It is harmless but it is
not a finished state; either finish pointing a URL at it or delete it before it
is mistaken for configured data.

## 17. Recommended sequencing deviation

§41's Phase 1 is `Market`, `MarketCountry`, `WebsiteMarket`. Gap #2 (no catalog
entity) means `WEBSITE_MARKET.default_catalog_id` and
`default_catalog_version_id` cannot be created as specified in Phase 1. Two
options, and this is a decision for the product owner rather than for the
implementation:

- **(a)** Omit both columns in Phase 1 and add them when a catalog subsystem
  lands, treating §15's "Market-specific catalog override" as Phase 4 work.
  Market-specific *assortment* still works via the existing visibility model.
- **(b)** Build `catalog` / `catalog_version` first, as a Phase 0.

Recommendation is **(a)**: §15 itself says "Do not create separate catalogs
merely because Markets differ. Prefer shared product identity plus Market
availability", which the existing visibility model already supports. Building a
catalog-version subsystem to satisfy two nullable FKs would be the larger and
less justified change.
