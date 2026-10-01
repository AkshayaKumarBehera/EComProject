# Store Management — Implementation Notes (Phases 1–7, complete)

This document covers all seven phases of the Store Management feature ("Prompt 11"). Phase 1
(§1–8) built a new `store` Gradle module owning all Store/Website/StoreLocation backend logic,
a tabbed Store Details screen in the Backoffice, and a real Store Locator page in the
storefront. Phase 2 (§9) built out Website Details into its own tabbed screen with real
multi-domain management, per-website catalog visibility, and full language/currency
assignment. Phase 3 (§10) added Channels and Warehouse assignment to Store Details, and
Payment/Delivery method assignment to Website Details. Phase 4 (§11) added a Promotions tab to
Store Details. Phase 5 (§12) added Tax and Configuration tabs to Store Details, mapping real
pre-existing schema — and explicitly did not build Inventory/Content/Search/richer-SEO
configuration, none of which has a real integration point in this codebase yet. Phase 6 (§13)
added Store and Website Audit tabs, bulk actions and CSV export on the Store List, and a
storefront preview link — no new backend at all. Phase 7 (§14) covered accessibility,
responsive layout, and a production-readiness review — explicitly not a visual diff against
the original Hybris screenshots, which are no longer available to compare against. The
original request specified 21 screens and ~80 endpoints across a dozen domain concepts — a
scope comparable to the entire media-management feature built earlier this session; §15 lists
what remains a known limitation rather than a still-open phase.

## 1. Architecture

```
commerce-platform/backend/store/    new Gradle module — the bounded context
  api/     StoreDirectory, StoreAdminService, WebsiteAdminService,
           StoreLocationService, WebsiteStatus — the only types other
           modules may depend on (ModuleBoundaryTest)
  domain/  Store, Website, StoreLocation entities;
           DefaultStoreAdminService, DefaultWebsiteAdminService,
           DefaultStoreLocationService
  persistence/  StoreRepository, WebsiteRepository, StoreLocationRepository

commerce-platform/backoffice/src/app/stores/    Store List, Store Details (tabbed)
commerce-platform/backoffice/src/app/shared/tabs/  new reusable tab-strip component
commerce-platform/storefront/src/app/features/store-locator/   Store Locator page
```

**Store's full extraction, not just new capability.** `Store`, `StoreDirectory`, and
`StoreAdminService` previously lived in `shared.store.*` — a cross-cutting concern read by
30 files across 6 modules (checkout, cart, every OCC controller, catalog, search, auth). Two
options were weighed: leave that existing code in `shared` and put only new capability
(Website, StoreLocation) in the new module, or move everything into one place. The wider,
more invasive option was chosen deliberately, for a single source of truth rather than Store
logic split across two modules.

**The circular-dependency trap this created, and how it was avoided.** `shared`'s own
`StoreContextFilter` imported `StoreDirectory`. Moving `Store` out of `shared` into a new
`store` module would force `shared` to depend on `store` — but `store`, like every module,
depends on `shared`, so `shared → store → shared` is a cycle Gradle refuses to build.
`StoreContextFilter` moved to `app` (the composition root, which depends on everything and
has nothing depending back) to break the cycle. `StoreContextHolder`/`StoreContext`
(the ThreadLocal and the plain record) have no dependency on `StoreDirectory` at all and
stayed in `shared` untouched, along with the nine call sites that read them.

**The ripple, precisely measured before moving anything:** 30 files imported
`shared.store.*`; 27 of them (everywhere outside `shared` itself) needed nothing more than a
straight import-path swap (`shared.store.StoreDirectory` → `store.api.StoreDirectory`), since
none of them touched `Store`/`StoreRepository` directly — only the two public interfaces.
Five modules (`app`, `catalog`, `sales`, `search`, `user`) gained a new
`implementation(project(":store"))` line. The full backend suite (773 tests, including
`StorePublishingIT` and every checkout/cart/OCC test that reads the moved code) was run and
confirmed green immediately after this slice, before any new capability was added on top.

## 2. Domain model

**Store** (existing, `store` table, unchanged shape) — a sales channel/storefront brand,
never a physical location. Gained `expectedVersion`/409-conflict handling on update (the one
real gap versus Media Configuration's own precedent) and `rowVersion` on its view. Its list
endpoint (`GET /admin/v1/stores`) deliberately kept its existing **unpaginated** flat-array
shape rather than gaining server-side pagination: the Publications screen and the Promotion
editor both already read this exact endpoint to populate a store picker, and changing its
response shape would have broken both of them for a resource whose realistic cardinality (a
handful of regional stores, not thousands) doesn't need pagination in the first place.

**Website** (new, `website` table) — a customer-facing storefront belonging to a Store. A
Store may have more than one. Fields: `code`, `name`, `status` (see §4), `websiteType`,
`domain` (unique), `baseUrl`, `secureUrl`, `defaultLocale`/`defaultCurrency` (FK into the
existing `locale`/`currency` tables — reused, not duplicated), `country`, `region`,
`timezone`, `contactEmail`, `contactPhone`, `logoMediaId`/`faviconMediaId` (FK into the
existing `media_asset` table from this session's earlier media-management work — a website's
logo is a media asset like any other, managed through the existing Media Library, not a new
upload mechanism), `seoTitle`, `seoDescription`, `checkoutEnabled`, `guestCheckoutEnabled`,
`customerRegistrationEnabled`, plus the standard `id`/`createdAt`/`updatedAt`/`rowVersion`.

**StoreLocation** (new, `store_location` table) — a physical/operational location: address,
geo (`latitude`/`longitude`), timezone, contact, `locationType`, `active`, and an exclusive
`primary` flag per store (a store's first location becomes primary automatically — a real
existing answer instead of a cold start, the same pattern Media's own set-primary uses for a
first-uploaded asset). Deliberately **not** the same table as `warehouse`: the codebase
already unifies "physical retail outlet" with `warehouse_type='RETAIL_STORE'`, but that table
is about stock/fulfillment, not address/geo/hours — a retail outlet that also fulfills orders
is a `StoreLocation` row *and* a `warehouse` row, linked by an operator, not a shared table.
This is the entity behind both the Backoffice's Locations tab and the storefront's Store
Locator page.

**Intentionally not modeled as a separate "StoreCatalog" entity.** The codebase has no
`Catalog` entity at all — one shared catalog with per-store visibility via `product_store`,
not N named catalogs per store (the same design decision an earlier migration, V19, already
made for Store itself). A Website's catalog visibility, when that tab is built, will reuse
that existing mechanism rather than inventing a `Catalog` concept the rest of the platform
doesn't have.

**Schema exists ahead of the Java mapping, for three concepts — deliberately.** The V24
migration also creates `store_channel`, `website_payment_method`, and
`website_delivery_method` tables, but none of them has a JPA entity, service, or screen yet.
This mirrors the exact precedent V19 already set for Store's own COD-policy and
merchant-routing columns: the schema is ahead of the admin screen, mapped when a screen
actually needs it, not stubbed speculatively ahead of one.

## 3. API surface (Phase 1)

```
GET    /admin/v1/stores                              unpaginated, unchanged shape
POST   /admin/v1/stores
GET    /admin/v1/stores/{code}
PUT    /admin/v1/stores/{code}                        now takes expectedVersion, 409 on conflict
PATCH  /admin/v1/stores/{code}/status                 (existing activate/deactivate endpoints)

GET    /admin/v1/stores/{storeId}/websites?page&size  -> { items, totalCount, page, size }
POST   /admin/v1/stores/{storeId}/websites
GET    /admin/v1/websites/{websiteId}
PUT    /admin/v1/websites/{websiteId}                 expectedVersion, 409 on conflict
PATCH  /admin/v1/websites/{websiteId}/status

GET    /admin/v1/stores/{storeId}/locations
POST   /admin/v1/stores/{storeId}/locations
PUT    /admin/v1/stores/{storeId}/locations/{locationId}
DELETE /admin/v1/stores/{storeId}/locations/{locationId}
PATCH  /admin/v1/stores/{storeId}/locations/{locationId}/primary

GET    /storefront/v1/store-locations?country=IN      public, unauthenticated
```

Website's list endpoint got real server-side pagination (`{ items, totalCount, page, size }`,
the same flat shape `AdminProductPage`/`AdminOrderPage` already use) — unlike Store's, nothing
existing depends on this brand-new endpoint's shape, so there was no backward-compatibility
reason to avoid it.

**Why the public locations endpoint lives under `/storefront/v1/`, not `/occ/v2/` or
`/admin/v1/`.** `/occ/v2/**` requires a `SCOPE_basic` OAuth2 token — a real customer or
anonymous-cart token, per `SecurityConfig`'s own contract. A store locator is exactly the
kind of page a shopper should see *before* ever obtaining one, matching the existing
`/storefront/**` prefix's own stated purpose ("browsing and the whole guest path stay open").
It follows the same `/storefront/v1/{resource}` shape `ProductDetailController` already uses.

Error shape is unchanged from the rest of the codebase: `BusinessException` → RFC 9457
`ProblemDetail` via the existing `GlobalExceptionHandler` — `{"title": "website.conflict",
"status": 409, "detail": "...", "code": "website.conflict"}`.

## 4. Status model and activation validation

Website uses `DRAFT` / `ACTIVE` / `INACTIVE` / `ARCHIVED`. Store's own status stayed a plain
`active` boolean — the existing, widely-read model (`StoreDirectory.resolve()` and others
query `WHERE active` directly) was left alone rather than retrofitted into a 4-state lifecycle
in this pass; that would have been a materially larger, riskier change than this phase's scope
justified, and the spec's own status list was offered as a fallback ("if the screenshots don't
define the complete lifecycle, use...") rather than a hard requirement.

Website activation (`PATCH .../status` with `ACTIVE`) validates: domain, base URL, default
locale, and default currency are all present. The original spec's full activation checklist
also includes payment/delivery/tax/inventory/content/SEO completeness — deferred to the phase
that introduces each of those relationships, since validating a relationship's completeness
before the relationship itself exists in the schema would only ever pass trivially.

## 5. Permissions and roles

New migration `V24__store_management.sql` seeds, following `V22`'s own exact pattern
(explicit per-role `INSERT`s, not a dynamic `SELECT ... LIKE`, so a later permission addition
can never silently widen what an existing role was actually reviewed and granted):

- Permissions: `STORE_VIEW`, `STORE_CREATE`, `STORE_EDIT`, `STORE_ARCHIVE`,
  `STORE_LOCATION_MANAGE`, `WEBSITE_VIEW`, `WEBSITE_CREATE`, `WEBSITE_EDIT`,
  `WEBSITE_ARCHIVE`, `WEBSITE_DOMAIN_MANAGE` — granted to `ADMIN`/`SUPER_ADMIN` automatically.
- New role `STORE_MANAGER` (`user.api.StaffRoles.STORE_MANAGER`) — the same "role scoped to
  one config surface" shape `MEDIA_MANAGER` already established — granted all ten permissions
  above.

Enforcement stays route-level `hasAnyRole` in `SecurityConfig`, matching every other module
(permission-table-driven `@PreAuthorize` remains explicitly deferred, separate work per V20's
own comment). The existing `/admin/v1/stores/**` GET/write rules gained `STORE_MANAGER`
alongside their existing roles; a new pair of rules covers the flat `/admin/v1/websites/**`
routes with the same policy.

## 6. Audit logging

`StoreOperationsService` (existing, extended) is the one façade for all three entities' writes
— `createStore`/`updateStore`/`activateStore`/`deactivateStore` (existing) plus
`createWebsite`/`updateWebsite`/`changeWebsiteStatus`/`createLocation`/`updateLocation`/
`deleteLocation`/`setPrimaryLocation` (new) — each wrapped `@Transactional` and calling
`StaffAudit.record(...)` in the same transaction as the change it describes, exactly like
`PromotionOperationsService`. No bespoke audit mechanism; the existing audit-trail viewer and
`StaffAuditQuery` read side need no changes to show these new event types.

## 7. Frontend

**Backoffice** (`backoffice/src/app/stores/`): the existing Store List (`stores.page.ts`) was
already built on the shared `DataGridComponent` and needed no changes. `store-edit.page.ts`
became a tabbed Store Details page (new `shared/tabs/` component — this design system had no
tabs primitive before): **General** (the existing single-form edit, unchanged), **Websites**
(inline list + inline create form + activate/deactivate), and **Locations** (inline list +
inline create form + set-primary + remove) are live; Channels, Catalog, Languages, Currencies,
Warehouses, Payment Methods, Delivery Methods, Promotions, Configuration, and Audit are present
as disabled "coming soon" tabs — the same visible-but-not-clickable pattern already established
for B2B Customer and Voucher in the explorer-tree nav, rather than either a dead link or a
tab that silently does nothing.

**Deviation from the original plan:** a separate global Website List screen (browsing every
website across every store at once) was not built. Website management lives entirely inside a
Store's own Websites tab, since a Website always belongs to exactly one Store and the spec
itself frames it that way; a cross-store view can be added later if it turns out to be needed,
without disrupting this structure.

**Storefront** (`storefront/src/app/features/store-locator/`): a new page finally gives the
"Store Locator" link already present in every page's header and footer somewhere real to go —
that link pointed at `/stores` with no matching route at all before this phase, on both the
header and footer. Fixed to the market-prefixed `marketPath('stores')` (`/in/stores`, matching
every other route's own convention) and backed by a real page reading the new public endpoint.
Rendered per request (`RenderMode.Server` in `app.routes.server.ts`), not prerendered, since
its content changes whenever an operator edits a location in the Backoffice.

## 8. Testing

**Backend**: `DefaultWebsiteAdminServiceTest` (duplicate code/domain rejection, version-conflict
rejection, activation validation) and `DefaultStoreLocationServiceTest` (first-location-becomes-
primary, set-primary demotes siblings) — 9 unit tests. `StoreManagementControllerIT` — 5
HTTP-level scenarios against a real Postgres (role enforcement, full create/fetch/update/activate
lifecycle, stale-version conflict, duplicate-domain rejection, location primary-assignment).
Full backend suite: 782 tests, all green, including the pre-existing `StorePublishingIT` and
every checkout/cart/OCC test touching the moved `Store`/`StoreDirectory` code.

**Frontend**: `store-locator.page.spec.ts` (2 tests: lists locations, shows an empty state).
The Backoffice's Store Details page has no dedicated spec yet — it inherited the existing
`store-edit.page`'s own pre-existing gap (no spec file existed for it before this phase either)
rather than this phase closing it; worth adding alongside a Phase 2 pass over Website Details.

**Live verification**: the dev database and both frontend dev servers were restarted after
this work landed (both had gone stale mid-session — the exact same "restart after a structural
change" gap noted in the earlier media-management work). Confirmed live: the V24 migration
applies cleanly against the existing dev database; every new admin route returns 401 (not 404)
unauthenticated, proving it's registered and protected; the public
`/storefront/v1/store-locations` endpoint returns `200 []` unauthenticated; the storefront's
`/in/stores` page renders server-side with the correct empty-state copy; the header/footer
"Store Locator" link resolves to `/in/stores` instead of the previous dead `/stores`.

## 9. Phase 2 — Website Details' remaining tabs

Phase 1 left Website management as an inline list on Store Details, with no drill-down: a
Website could be created and activated, but not really configured. Phase 2 gives it a real
tabbed Details screen of its own (`backoffice/src/app/stores/website-details.page.ts`, routed
flatly at `/websites/:websiteId` — matching the backend's own flat `/admin/v1/websites/{id}`
addressing, not nested under its Store's code) and builds out the four tabs the original
roadmap named: **General** (now the full field set — website type, region, base/secure URL,
default locale/currency, country, timezone, contact details, SEO title/description, the three
checkout flags — plus Activate/Deactivate/Archive), **Domain and URLs**, **Catalog**,
**Languages**, and **Currencies**. The Store Details page itself is unchanged; a Website's code
in its inline list is now a link into this new screen.

**Multi-domain (`website_domain`, new table, migration V25).** `website.domain` (V24) does not
disappear — every existing uniqueness check and the activation-validation rule from §4 still
read it, and retrofitting all of that to a join table was a materially larger change than this
tab needed. Instead `website.domain` becomes a denormalized "current primary domain" cache,
and `website_domain` is the real one-to-many underneath it: `id`, `website_id`, `domain`
(globally unique), `is_primary` (a partial unique index enforces at most one per website),
`verified`/`verified_at`, `created_at`. `WebsiteDomainService` (new, `store.api`) is the single
place that keeps the two in sync — `add` makes a website's first-ever domain primary
automatically (the same "first thing added becomes the default" pattern Phase 1's own
`StoreLocation` primary-assignment already established), `setPrimary` demotes the sibling and
writes the new value onto `website.domain` in the same transaction, `remove` refuses to delete
either a website's only domain or its current primary (promote another one first). The
existing flat `PUT /admin/v1/websites/{id}` domain field still works — `StoreOperationsService.
updateWebsite` now calls a `syncPrimaryDomain` step afterward, so a General-tab edit and a
Domain-tab promotion can never leave the scalar and the table disagreeing about which domain is
current. One planned piece from the original spec — domain verification — is a manual
`POST .../domains/{id}/verify` flip for now, not an actual DNS/TXT-record check; wiring a real
verification mechanism is out of scope until this feature needs to gate anything on it.

**Per-website catalog visibility (`product_website`, new table, migration V25).** Built by
mirroring `product_store`/`ProductPublishingService`/`DefaultProductPublishingService` from the
`catalog` module class-for-class, one level down at the Website — the same "one shared catalog,
per-site visibility, no separate Catalog entity" decision §2 already documents for Store itself,
now extended the same way for Website since two websites on the same Store routinely carry
different assortments (e.g. wholesale vs. retail). `WebsiteProductPublishingService`
(`catalog.api`) takes a `websiteId` directly rather than a code — a Website has no code-based
addressing anywhere else it's referenced, unlike Store — and depends on a new, minimal
`store.api.WebsiteDirectory` (an `exists(UUID)` check only, the Website-scoped counterpart to
the existing read-only `StoreDirectory`) to confirm a website id is real without the `catalog`
module needing the `Website` JPA entity itself. `ProductQueryService.publicationsInWebsite`
reuses the existing `AdminPublicationRow`/`AdminPublicationPage` records as-is (identical shape
to the store-scoped version; the caller already knows which website it asked about) rather than
duplicating them with a renamed field. The Backoffice's Catalog tab reuses the existing
`DataGridComponent`/bulk-actions pattern verbatim from the Publications screen
(`publications.page.ts`), just scoped to one website with no store-picker.

**Languages and Currencies (`website_language`/`website_currency`, tables already existed from
V24).** `WebsiteLocalizationService` (new, `store.api`/`store.domain`) is JDBC, not JPA — these
two tables have no surrogate id, only the `(website_id, locale|currency)` composite key, and
every operation is a single-statement upsert or delete, the same reasoning `StoreDirectory`
already applies to their sibling `store_locale`/`store_currency` tables. Business rule enforced
in the service, not the database: a website's default language/currency can never be removed or
disabled without assigning a different default first (checked before the delete/disable, not
left to a constraint) — mirrored identically for both languages and currencies. The Backoffice
tabs are plain text-entry-and-list, matching how `defaultLocale`/`defaultCurrency` are already
entered as free text everywhere else in this feature rather than picked from a dropdown (there
is no locale/currency picker component anywhere in this design system yet).

**A flush-ordering bug found and fixed during this phase.** The partial unique index on
`website_domain(website_id) WHERE is_primary` is not deferrable — Postgres has no deferrable
*partial* unique constraint — so `setPrimary`'s original implementation (mutate the old primary
entity, then the new one, let Hibernate's dirty-checking flush both at commit) intermittently
violated it: Hibernate flushes dirty entities in persistence-context load order, not call order,
and the target entity had been loaded *before* the one being demoted, so its promotion could
flush first, leaving two rows with `is_primary = TRUE` in the same statement batch. Fixed by
calling `saveAndFlush` on the demoted entity explicitly before mutating the target, forcing the
demotion to commit as its own statement first. Caught by the new IT test
(`domain_lifecycle`) before this ever reached a real deployment.

**Testing**: `DefaultWebsiteDomainServiceTest` — 8 unit tests (first-domain-becomes-primary,
duplicate rejection, refuses removing the only/primary domain, set-primary demotes the sibling
and syncs the website, verify). `StoreManagementControllerIT` gained 4 new HTTP-level scenarios
covering domain lifecycle/removal, language/currency lifecycle with default-protection, and
full website-catalog publish/unpublish — bringing that file to 9 scenarios. Full backend suite
green throughout (all pre-existing tests plus these). No new Backoffice unit test was added for
`website-details.page.ts` — consistent with the existing gap already noted in §8 for
`store-edit.page.ts` (no admin CRUD page in `stores/` has a spec today); Backoffice build and
its existing 26 tests stay green. Live-verified: the V25 migration applies cleanly against the
existing dev database (with a backfill inserting every pre-existing website's `domain` as its
first, primary, pre-verified `website_domain` row), and every new route
(`/admin/v1/websites/{id}/domains`, `.../languages`, `.../currencies`, `.../products`) returns
401 unauthenticated rather than 404, proving it's registered and protected.

## 10. Phase 3 — Channels, Warehouse assignment, Payment/Delivery method assignment

Store Details gains two more live tabs (**Channels**, **Warehouses**); Website Details gains
two more (**Payment Methods**, **Delivery Methods**).

**Channels** (`store_channel`, table already existed from V24 — this phase adds the Java
mapping and screen). `StoreChannelService`/`DefaultStoreChannelService` mirror
`StoreLocationService`'s own shape exactly, including "a store's first channel becomes primary
automatically." A new `StoreChannelStatus` enum (`DRAFT`/`ACTIVE`/`INACTIVE`/`ARCHIVED`) was
added rather than reusing `WebsiteStatus` — that type's own javadoc calls it "a Website's
lifecycle," and reusing it for a different entity would have made that doc wrong.

**Warehouse assignment — no new table.** The original plan for this migration created a new
`store_warehouse` table shaped for the job; the very first test run caught that
`store_warehouse` **already exists**, seeded in V1, already read by the `inventory` module's
own `WarehouseQueryRepository` for order-sourcing and BOPIS pickup lookups (`ORDER BY
sw.priority DESC`). It simply had no admin write API. The migration was rewritten to add only
the new permissions, and `StoreWarehouseService` was built as pure JDBC directly over the
existing `(store_id, warehouse_id, priority)` composite-key table — no surrogate id, no
`active` flag exists on the join row itself (a warehouse is disabled by unassigning it, or by
`warehouse.active` at the source), matching the table exactly rather than adding columns the
existing sourcing logic doesn't have or need. This is the same "read the foreign table
directly rather than add a module dependency" choice `WebsiteDirectory` already makes for
`catalog`'s benefit — `store` still has no compile-time dependency on `inventory`.

**Payment/delivery method assignment** (`website_payment_method`/`website_delivery_method`,
tables already existed from V24). `WebsiteCommerceMethodsService` covers both in one service —
`WebsiteLocalizationService`'s own reasoning for languages/currencies applies here too. Every
JPA entity's boolean "is this the default" column is mapped as `primary`/`isPrimary()`, not
`isDefault()` — a boolean field named `isDefault` introspects to the Java Beans property name
`default` (a reserved word), which is exactly the kind of ambiguity `WebsiteDomain`'s own
`is_primary`/`primary` naming already sidesteps; the same convention is used here for
consistency, on top of a `is_default` database column that predates this decision (V24).
`merchant_account` has no name column (only `gateway` + `merchant_id`) and `delivery_mode`'s
name lives in a per-locale translation table — both are read directly via JDBC for the
"available" picker lists rather than pulled through a new cross-module service call.

**Testing**: `StoreManagementControllerIT` gained 4 more scenarios (channel lifecycle,
duplicate-channel-code rejection, warehouse assign/reprioritize/unassign, payment+delivery
method lifecycle with default-protection) — 13 scenarios total in that file. Full backend
suite green. Live-verified: every new route (`/admin/v1/stores/{id}/channels`, `.../warehouses`,
`/admin/v1/websites/{id}/payment-methods`, `.../delivery-methods`) returns 401 unauthenticated
rather than 404.

## 11. Phase 4 — Promotions assignment

Store Details gains a **Promotions** tab: which promotions run on this store, assignable and
unassignable from the store's own side.

**No new schema, no new promotion-write mechanism.** `PromotionAdminService.PromotionDetails`
already carried a `storeIds` field, synced to the existing `promotion_store` join table by the
promotion editor's own `create`/`update` (`DefaultPromotionAdminService.syncStores`) — Phase 4
adds the *reverse* direction only. `PromotionAdminService.listByStore(storeId)` is a new,
small read method (every promotion with this store already in its `storeIds`, mirroring
`listAll`'s own query shape with the extra `promotion_store` join); `PromotionOperationsService.
assignStore`/`unassignStore` are new, audited methods that read a promotion's current full
`PromotionDetailView`, add or remove one store id, and call the *existing* `update(code,
details)` — there is no separate "membership" write path.

**A real, disclosed consequence of reusing `update` rather than adding one.** `update`'s own
javadoc already states that editing a `PUBLISHED`/`INACTIVE` promotion moves it to `MODIFIED`
and takes it out of evaluation until republished — assigning or unassigning a store from this
new tab is, mechanically, editing the promotion, so it inherits that exact behavior. This
wasn't hidden or worked around: the Backoffice tab's own copy states it, and the success toast
after assigning says so too, rather than assigning silently and leaving an operator to discover
days later that their "already-live" promotion quietly stopped firing.

**Testing**: `StoreManagementControllerIT` gained 1 more scenario — assign, verify via both the
store's own list and the promotion's own `storeIds`, then unassign — 14 scenarios total in that
file. Full backend suite green, backoffice build + 26 tests green. Live-verified: the new
`/admin/v1/stores/{id}/promotions` routes return 401 unauthenticated rather than 404.

## 12. Phase 5 — Store Tax and Configuration (scoped down from the original five)

The original Phase 5 bundled five concerns: Store/Website Configuration, Tax, Inventory,
Content, Search, SEO. Two of those had real, existing, unmapped schema to build on; the other
three did not, and this phase does not fabricate screens for concerns nothing in this codebase
is wired to yet.

**Tax and Configuration — real gaps, not new schema.** `Store`'s own entity javadoc (written in
Phase 1) already said it: "the schema carries a good deal more... that a later 'system
configuration' screen can map when it needs them, not ahead of one." V5 (`cod_enabled`,
`cod_surcharge`, `cod_max_order_value`) and V19 (`net_pricing` was already there; V19 added
`external_tax_enabled`, `tax_estimation_enabled`, `order_process_code`/`return_process_code`,
`customer_allowed_to_ignore_suggestions`, `captcha_check_enabled`, `express_checkout_enabled`,
`checkout_flow_group`, `pickup_in_store_mode`, `requested_retrieval_date_enabled`) had already
added every one of these columns to `store` — none had a Java mapping. This phase maps them as
two new typed records on `StoreAdminService` (`TaxConfiguration`, `CheckoutConfiguration` —
literally the "typed section objects, not a key-value blob" the original roadmap asked for),
two new methods (`updateTaxConfiguration`, `updateConfiguration`, each with the same
`expectedVersion`/409-conflict handling every other Store/Website write already uses), and two
new Store Details tabs (**Tax**, **Configuration**).

**Deliberately not built, and why — no fabricated screens for concerns with no real hook:**
- **Inventory Configuration**: no Store/Website-level inventory column exists anywhere in this
  schema (safety stock and backorder policy are per-variant-per-warehouse, in `stock_level` —
  a different, already-served concern). Nothing to map.
- **Content Configuration**: there is no CMS/content module in this codebase at all.
- **Search Configuration**: V19's own migration note says this explicitly — "this platform's
  search engine is a Spring bean choice via `ProductSearchService`, not per-store config."
- **Richer SEO**: Website already has `seoTitle`/`seoDescription` (Phase 1), but a grep of the
  storefront found neither is actually read anywhere — no page sets a `<title>`/`<meta
  name="description">` from Website data today (the storefront has no concept of "which Website
  is this request for" yet; it resolves Store via market context, not Website). Adding more
  admin-only SEO fields nothing renders would be exactly the kind of speculative schema this
  session has repeatedly avoided; wiring a real per-website SEO default into the storefront is
  a bigger, separate change (introducing Website resolution into the request pipeline) than a
  documentation-note-sized deviation should take on unilaterally.

**Testing**: `StoreManagementControllerIT` gained 2 more scenarios (tax round-trip with a
stale-version conflict check, full configuration round-trip) — 16 scenarios total in that file.
Full backend suite green, backoffice build + 26 tests green. Live-verified against a restarted
backend: Hibernate's schema validation against the real dev database passed at startup (it
would have failed loudly on any of the newly-mapped columns being missing or mistyped), and the
existing IT suite exercises the same entity mapping against a real, freshly-migrated Postgres.

## 13. Phase 6 — Audit screens, bulk actions, export, storefront preview

No new backend at all — every piece of this phase is a Backoffice-only addition over
infrastructure that already existed.

**Store and Website Audit tabs.** `AuditAdminApi`/`/admin/v1/audit` (ADMIN-only, generic,
filterable by `entityType`/`entityId`) already existed and already backs the standalone Audit
page and Media Configuration Audit — this phase just points two more filtered views at it,
exactly the "no new audit infrastructure needed, just a filtered view" the roadmap called for.

**A real inconsistency this surfaced, and how it was handled without rewriting history.**
Every `audit.record(...)` call across Phases 1–5 used either the store/website's **code** or
its **UUID id** as `entityId`, inconsistently — six Store-level events use `code`, two
(`STORE_WAREHOUSE_ASSIGNED`/`UNASSIGNED`) use the UUID; three early Website events
(`WEBSITE_CREATED`/`UPDATED`/`STATUS_CHANGED`, from Phase 1) use `code`, everything since Phase
2 uses the UUID. Rewriting five phases' worth of already-tested, already-committed audit calls
to pick one convention was judged riskier than the alternative: each Audit tab queries
`entityId=code` and `entityId=<uuid>` in parallel and merges the two result sets client-side
(deduped by audit row id, sorted by `createdAt` descending). Not paginated server-side — audit
volume for one store or website is realistically small, so both tabs show the most recent 50
rows and stop there rather than building cross-source pagination for a volume that doesn't need
it.

**Bulk actions and export** landed on the Store List (`stores.page.ts`) — the one list screen in
this feature already built on `DataGridComponent`, which already supports both (see the
Publications screen's own bulk-publish precedent). Bulk Activate/Deactivate and a CSV export
button were added there; the reusable `shared/csv.ts` helper (already used by Reports) needed no
changes. The Websites tab inside Store Details stays a plain inline list, as Phase 1 built it —
converting it to `DataGridComponent` to gain bulk actions there too was judged a bigger change
than this phase's scope, since no separate Website List screen exists to justify it (see Phase
1's own "Deviation from the original plan" note).

**Storefront preview** is a plain link on Website Details' header, pointing at the website's own
`secureUrl` (falling back to `baseUrl`) — the simplest, already-correct answer once a Website
carries its own URL, needing no new state or endpoint.

**Testing**: no new backend surface, so no new backend tests. Backoffice build and its existing
26 tests stay green — no page here had a spec before this phase and none was added, consistent
with the gap already noted in §8 for every admin CRUD page in `stores/`. Live-verified: both
frontend dev servers restarted and serve correctly against the unchanged, already-running
backend.

## 14. Phase 7 — Accessibility, responsive layout, production-readiness review

**Visual refinement against the original Hybris screenshots was not done.** Those screenshots
were attachments to the original request at the start of this session and are not available to
re-examine now — there is nothing to diff against. Rather than skip the phase outright, its
other three stated concerns (accessibility, responsive layout, production hardening) are real
and independently checkable, so this pass covers those.

**Accessibility — mostly already in place, one real gap fixed.** Auditing every component this
feature touches or reuses found the shared primitives already solid: `TabsComponent` already
uses `role="tablist"`/`role="tab"`/`aria-selected`; the toast stack already has `role="status"
aria-live="polite"`; `ErrorStateComponent` already has `role="alert"`; every status pill shows
its state as text, never color alone; `DataGridComponent`'s selection checkboxes already have
`aria-label`s and its clickable rows are already keyboard-operable
(`tabindex`/`keydown.enter`). The one real, fixed gap: the new "Preview storefront ↗" link's
arrow is now `aria-hidden`, so a screen reader reads the label without an unlabelled glyph.
Not done: no global custom `:focus-visible` styling exists in this app (only
`DataGridComponent`'s own clickable rows define one) — every other interactive element relies
on the browser's native focus ring, which is present and functional, just unbranded. Restyling
it app-wide is a design-system change well outside Store Management's scope, not an
accessibility break.

**Responsive layout — one shared-component fix, two feature-scoped ones.**
`DataGridComponent`'s table now scrolls within its own `overflow-x: auto` wrapper instead of
either squeezing every column unreadably thin or forcing the whole page to scroll sideways —
fixed at the shared-component level since every list screen in the Backoffice renders through
it, not just Store Management's. The Store/Website Details pages' two- and three-column form
rows (`​.row`, `.row.checkboxes`) collapse to one column under 640px, and their `.card` gets an
`overflow-x: auto` safety net for the plain `.mini-table` markup the inline Websites/Locations/
Channels/Domains/Languages/Currencies/Payment/Delivery lists all use (none of those are on
`DataGridComponent` — see Phase 6's own note on why the inline lists stayed as they are).

**Production-readiness — a checklist of what's already true, not new code.** Every write in
this feature already goes through the pattern established since Phase 1: `expectedVersion`/409
optimistic-locking on every editable entity, `@Transactional` + `StaffAudit.record(...)` in the
same transaction as the change it describes, `BusinessException` → RFC 9457 `ProblemDetail` for
every error path, `@NotBlank`/type-level validation on every request DTO, and route-level
`hasAnyRole` enforcement matching every other module. Two things stay open, both pre-existing
and outside this feature's authority to close unilaterally: no permission-table-driven
`@PreAuthorize` (deferred platform-wide since V20, not something Store Management alone should
take on) and the checked-in JWT development secret (a whole-application security gate the app
itself already refuses to stay quiet about at every startup — unrelated to Store Management,
not touched).

**Testing**: no backend change, so no new backend tests; the full backend suite was not re-run
for this phase since nothing in it changed. Backoffice build and its existing 26 tests stay
green. Live-verified: both frontend dev servers restarted and serve correctly.

## 15. Known limitations

- Store's own status stays a boolean (`active`), not the 4-state lifecycle Website has — see §4.
- The public Store Locator has no map, filtering beyond `country`, or pagination — a
  deliberately minimal first version of a page that didn't exist at all before Phase 1.
- `StoreChannel`, `website_payment_method`, and `website_delivery_method` have tables but no
  Java mapping or screen yet (§2, §10).
- No permission-level (`@PreAuthorize`) enforcement — role-level only, matching every other
  module in this codebase today (§5).
- Domain verification is a manual flag, not a real DNS/TXT-record check (§9).
- No locale/currency picker component exists yet — Languages/Currencies (like `defaultLocale`/
  `defaultCurrency` everywhere else in this feature) are free-text entry, not a dropdown of
  known values (§9).
