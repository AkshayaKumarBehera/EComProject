# Store Management — Implementation Notes (Phase 1)

This document covers Phase 1 of the Store Management feature ("Prompt 11"): a new `store`
Gradle module owning all Store/Website/StoreLocation backend logic, a tabbed Store Details
screen in the Backoffice, and a real Store Locator page in the storefront. The original
request specified 21 screens and ~80 endpoints across a dozen domain concepts — a scope
comparable to the entire media-management feature built earlier this session. This phase
builds the foundation and the highest-value slice end to end (Store, Website, StoreLocation);
§9 below is the explicit roadmap for what Phases 2–7 still cover.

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

## 9. Roadmap (not built in this phase)

Carried forward from the original 7-phase plan, in the same order:

- **Phase 2**: Website Details' remaining tabs (Domain and URLs richer management — multiple
  domains, verification status; Catalog visibility; Languages/Currencies).
- **Phase 3**: Channels (`StoreChannel`, table already exists — see §2), Warehouses assignment,
  Payment/Delivery method assignment (`website_payment_method`/`website_delivery_method`
  tables already exist — see §2).
- **Phase 4**: Promotions assignment.
- **Phase 5**: Store/Website Configuration (typed section objects, not a key-value blob), Tax,
  Inventory, Content, Search, SEO (beyond the two scalar SEO fields Website already has).
- **Phase 6**: Store Audit / Website Audit screens (reusing the existing audit-trail viewer,
  the same way Media Configuration Audit already does — no new audit infrastructure needed,
  just a filtered view), bulk actions, export, a storefront preview action.
- **Phase 7**: Visual refinement against the original Hybris screenshots, accessibility,
  responsive-layout pass, production hardening.

## 10. Known limitations

- Store's own status stays a boolean (`active`), not the 4-state lifecycle Website has — see §4.
- The public Store Locator has no map, filtering beyond `country`, or pagination — a
  deliberately minimal first version of a page that didn't exist at all before this phase.
- `StoreChannel`, `website_payment_method`, and `website_delivery_method` have tables but no
  Java mapping or screen yet (§2, §9).
- No permission-level (`@PreAuthorize`) enforcement — role-level only, matching every other
  module in this codebase today (§5).
