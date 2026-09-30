# Wave 5 — Backoffice/Admin Architecture Report

Written in response to a request to build a dedicated admin/backoffice application "similar in
business capability to SAP Commerce Backoffice." This is Prompt 1 of that request, honoured
literally: inspection and a written architecture report before any implementation code.

This is not a greenfield decision. `migration-phase9-10-build-roadmap.md` already scoped this
exact work as **Wave 5** ("Angular admin app covering the capability list extracted from the
Backoffice analysis: catalog/product/variant/media/pricing, CMS authoring, search config +
merchandising, promotion rule builder, coupon management, order management, customer support,
translation, store config"), sized for a 3-person squad (1 backend, 2 Angular), and flagged its
own top risk as **R7: admin app scope balloon**, mitigated by "prioritise by daily-use frequency."
Everything below is written against that existing plan, not instead of it.

---

## 0. Conflicts to resolve before Prompt 2

The requested target architecture and technology list, read literally, would introduce five
things that conflict with decisions already made and working in this repository. None of the
five is wrong in the abstract — each is a legitimate way to build an admin app — but adopting
them here means *reversing* an established, tested decision, not filling a gap. Flagging all
five now, once, rather than silently picking a side on each as it comes up module by module.

| # | Requested | Already established here | Recommendation |
|---|---|---|---|
| 1 | NgRx for state management | Angular 22 signals everywhere — `CartStore`, `WishlistStore`, `StaffAuthStore`, every admin page — zero NgRx or RxJS-store usage in the whole storefront app | **Keep signals.** NgRx solves problems (large normalized entity caches shared across many unrelated features, time-travel debugging, complex cross-cutting side-effect orchestration) that a backoffice CRUD-per-module app doesn't have. Introducing it means two state paradigms in one Angular workspace for no capability gain. |
| 2 | Angular Material / enterprise component library | A hand-built design system (`storefront/src/theme/kala/tokens.scss`, custom `PagerComponent`, custom form/table markup throughout backoffice pages) — zero Angular Material or any component library dependency anywhere in the app | **Build a small custom component set** (§D), matching the pattern already used. Material is heavier than this app needs and would sit stylistically apart from the existing pages unless every one of them were also reskinned. |
| 3 | OAuth2/OIDC for admin auth | Storefront customer auth *is* OAuth2/OIDC-shaped (`/authorizationserver/oauth/token`, OCC `SCOPE_basic`). Staff auth is deliberately a **separate, simpler** custom JWT flow (`/staff/auth/login`, `StaffAuthController`, `roles` claim, `typ:"staff"` on the token) — see `SecurityConfig`'s own comment: staff and customer tokens are kept apart on purpose. | **Keep the staff JWT flow**, extend it (§G) rather than migrating to OIDC. Nothing about "admin needs OIDC" is true here — OIDC solves federated/external-IdP login, which isn't a stated requirement, and this project already has one working, audited, tested auth path for staff. |
| 4 | Redis / Kafka "where appropriate" | Neither exists in this codebase today. Cross-module workflow already runs on a **transactional outbox** (`shared.outbox.OutboxWriter`/`OutboxDispatcher`), which is how `search`, `payment`, `sales`, `notification` already communicate. `migration-phase9-10-build-roadmap.md` itself flags Kafka as **R2: "designed from scratch, no reference implementation"** — i.e. it was a planned risk, not a shipped decision. | **No Redis/Kafka for the backoffice work itself.** The admin app is a REST client like the storefront; it needs nothing from either. If Kafka is ever adopted, that's a platform-wide decision independent of this app, made deliberately, not introduced as a side effect of "the admin app wanted it." |
| 5 | `/apps`, `/backend/{commerce,identity,catalog,...}` folder layout, separate deployable backend services per bounded context | Actual layout: `storefront/` (one Angular app), `commerce-platform/` (one Gradle **modular monolith** — `catalog`, `pricing`, `promotion`, `inventory`, `billing`, `sales`, `user`, `notification`, `payment`, `wishlist`, `review`, `search`, `shared`, `app`), with **ArchUnit-enforced** module boundaries (`ModuleBoundaryTest`) — "one deployable, mechanical extraction later" is the *stated design intent*, not an oversight. | **Keep the modular monolith.** The backend needs zero new modules to serve a backoffice — every module already exists and already has (or needs only new) `admin` packages/controllers inside it, matching the existing `admin.web.SearchIndexAdminController` pattern. Splitting into per-context deployables is a real, large, separate decision this report is not the place to make implicitly. |

**Adopted as-is from the request, no conflict:** Angular (already the framework), TypeScript, RxJS
(used for interop, e.g. `toSignal(route.queryParamMap)`), Spring Boot/Spring Security/PostgreSQL/
Flyway (all already in place), role-based navigation, route guards, permission-based visibility
(the mechanism exists — `staffAuthGuard` + route `data.roles` — it just needs to grow from 4
routes to the full module list), and the **separate Angular application** decision itself — see
§1.

---

## 1. Current architecture (A)

### Backend
One Gradle multi-module build, `commerce-platform/`, one Spring Boot deployable (`app`). Modules:
`shared` (cross-cutting: outbox, `StoreContext`, `BaseEntity`, error types — no business module may
depend on another business module's `.domain`/`.persistence`, only its `.api`, enforced by
`ModuleBoundaryTest`), `catalog`, `pricing`, `promotion`, `inventory`, `billing`, `sales`,
`user` (identity — both customer and staff), `notification`, `payment`, `wishlist`, `review`,
`search`. Postgres via Flyway, migrations `V1`–`V19` at time of writing. No JPA entity for
`store` — read via raw JDBC (`StoreDirectory`); most admin-facing reads in `catalog`/`sales`
are hand-written SQL for the same reason (`CatalogListingRepository`, `PriceRowRepository`, etc.)
— entities are used where write-side domain invariants matter, raw SQL where a screen just needs
a shaped read.

### Frontend
One Angular 22 app, `storefront/`, SSR-capable (zoneless, signals-first, no NgModules). Three
top-level areas under `src/app/`:
- `features/` — the customer storefront (home, category, search, product, cart, checkout,
  account, orders, wishlist), all under a `:market/...` route prefix.
- `backoffice/` — the *existing* admin surface, **already lazy-loaded but not a separate
  application** — it's a route tree (`backofficeRoutes`) mounted outside `:market/...`, sharing
  the same `angular.json` project, same build, same deployed bundle as the storefront. It has:
  its own auth (`StaffAuthStore`, JWT stored separately from the shopper's token, `staffAuthGuard`,
  `staffAuthInterceptor`), its own shell (`BackofficeShellComponent`), and eight feature pages —
  Orders, Returns (list + detail), Reviews, Catalog (a merchandiser toolbench: product browse +
  single-attribute/media/category/reference editing, not full product CRUD), Prices, Stock,
  Search-index, Operators (staff account + role management).
- `shared/` — cross-cutting storefront components (`PagerComponent`, `ProductCardComponent`,
  price formatting, etc.) — **already reused by backoffice pages today** (`PagerComponent` is
  imported by three admin pages), which is the seed of the "reusable design system" this report
  formalizes in §D.

### What's genuinely missing today
No Product **create/edit** UI (only browse + narrow attribute/media edits), no Category tree UI,
no Catalog concept distinct from category at all (deliberately — see §5.1), no Brand management
UI, no Warehouse management UI, no Customer management UI, no Promotion/Voucher admin UI (backend
domain exists in `promotion`; no admin screens), no CMS (no CMS domain model exists anywhere in
the backend — this would be new from zero, not a UI gap over an existing model), no Reports, no
fine-grained Permission UI (4 fixed roles, not per-action permissions), no bulk operations, no
import/export.

---

## 2. Target Backoffice architecture (B)

A second, independently deployed Angular application, `apps/backoffice` (adopting the requested
folder rename — see §5.4 for the concrete migration steps), consuming the *same* `commerce-platform`
REST APIs the storefront does, under the existing `/admin/**` and `/staff/**` path families.
Backend stays a single deployable; the split is at the frontend only, which is where the actual
pain of the current setup lives (a customer-facing bundle and its build pipeline coupled to
unrelated admin work; a staff auth guard living inside the customer app's dependency graph).

```
                    Customer Storefront (apps/storefront)
                                   │
                         /storefront/**, /account/**, /occ/**
                                   │
                    ┌──────────────▼───────────────┐
                    │     Spring Boot Backend      │   commerce-platform/
                    │  (one deployable, modular)   │   catalog·pricing·promotion·inventory
                    │                              │   sales·user·payment·wishlist·review
                    │   /admin/**  /staff/**       │   search·notification·billing·shared
                    └──────────────┬───────────────┘
                                   │
                              PostgreSQL
                                   ▲
                         /admin/**, /staff/**
                                   │
                    Admin / Backoffice (apps/backoffice)
```

Both frontends are peers, not one embedded in the other. No shared Angular build artifact between
them; shared *design tokens* (colors, spacing, type scale) are duplicated or published as a small
internal package once real duplication pain shows up — not speculatively factored out before
there are two real consumers of it (see the "don't design for hypothetical future requirements"
principle already governing this codebase's own style).

---

## 3. Module decomposition (C)

Every module below already has a real domain model in `commerce-platform` unless marked **(new
domain)**. "Admin surface" = new `admin.web` controllers + Angular feature module; "Extend" =
existing admin surface needs broadening; "New" = nothing exists yet on either side.

| Module | Backend domain | Current admin surface | Work needed |
|---|---|---|---|
| Dashboard | — | none | New (composed from other modules' summary endpoints) |
| Product Management | `catalog` | browse + narrow edits | Extend heavily — full CRUD, lifecycle, tabs (§ Prompt 3 scope) |
| Product Variant Management | `catalog` (`product_variant`, `variant_axis*`) | none (variant read-only via product lookup) | New — variant generator UI |
| Category Management | `catalog` (`category`, `category_parent` DAG) | none | New — tree UI |
| Catalog Management | **no separate concept** — one shared catalog, per-store visibility (`product_store`) | n/a | **Re-scope, don't port** — see §5.1 |
| Brand Management | `catalog` (`brand`) | none | New |
| Attribute Management | `catalog` (`attribute_definition`/`attribute_option`, Tier-3 EAV) | single-value editor inside Catalog page | Extend — definition CRUD, category assignment |
| Media Management | `catalog` (`product_media`, `media`) | single attach form | Extend — library/browser (§L) |
| Inventory Management | `inventory` | Stock page (adjustments) | Extend — receipts, counts, thresholds |
| Warehouse Management | `catalog`/`shared` (`warehouse`, `store_warehouse`) | none | New |
| Store Management | `shared` (`store` + V19 additions) | none | New |
| Pricing Management | `pricing` | Prices page | Extend |
| Promotion Management | `promotion` | none | New |
| Voucher/Coupon Management | `promotion` (`coupon`, `cart_coupon`) | none | New |
| Customer Management | `user` | none | New |
| Customer Groups | `user` (`customer_segment` — confirm exact table) | none | New |
| Cart Management | `sales` | none (carts are ephemeral; read-only admin view at most) | New, low priority — abandoned-cart visibility only |
| Order Management | `sales` | Orders page | Extend |
| Payment Management | `payment` | none (payment status visible via order) | New — transaction ledger view, refund trigger |
| Shipping/Delivery | `sales`/`inventory` (`delivery_mode`, `delivery_cost`, `fulfilment_process`) | none | New |
| Returns/Refund | `sales`/`billing` | Returns pages | Extend |
| Wishlist Management | `wishlist` | none | New, low priority — support/lookup only |
| Review Management | `review` | Reviews page | Extend |
| CMS/Content | — | none | **New domain** — biggest net-new item, see §5.2 |
| Search Management | `search` | Search-index page (reindex trigger only) | Extend — synonyms/facet visibility/merchandising |
| Reports | — | none | New — starts as read models over existing tables, not a new analytics stack |
| User Management (staff) | `user` | Operators page | Extend |
| Role Management | `user` (`StaffRoles` — fixed set of 4) | Operators page (assign existing roles) | **Scope decision needed** — see §5.3 |
| Permission Management | — | — | **Scope decision needed** — see §5.3 |
| Audit Logs | `user` (`staff_audit`) | none (write-only today) | New — read/browse UI |
| System Configuration | `shared`/`store` | none | New, small — store attribute editor (V19 fields) |
| Notification Management | `notification` | none | New — template/log viewer |

---

## 4. Frontend architecture (D)

**Structure**, mirroring the storefront's own proven layout:
```
apps/backoffice/src/app/
  core/         # AdminAuthStore, http interceptor, StoreContext-equivalent for admin, permission service
  shared/       # the design system — see below
  features/
    dashboard/
    products/
    categories/
    brands/
    attributes/
    media/
    inventory/
    warehouses/
    stores/
    pricing/
    promotions/
    vouchers/
    customers/
    orders/
    payments/
    shipping/
    returns/
    reviews/
    cms/
    search/
    reports/
    users/            # staff accounts
    roles/            # if §5.3 decides to build it
    audit/
    settings/
    notifications/
```

**State**: signals, one `*.store.ts` per feature (matching `CartStore`/`WishlistStore`), not one
global store. A list page owns a `signal<Page<T>>`, filters as signals, a computed request object
— the exact pattern `category.page.ts`/`search.page.ts` already use in the storefront, proven
this session at real scale (facets, infinite scroll, quick-add).

**Reusable components** (the request's list, adopted as-is — this is good scope regardless of the
NgRx/Material question):
`AdminShell`, `AdminHeader`, `AdminSidebar`, `Breadcrumb`, `DataTable`, `SearchBar`, `FilterPanel`,
`Pagination` (evolve the existing `PagerComponent` rather than replace it), `SortControl`,
`EntityForm`, `EntityDetails`, `ConfirmationDialog`, `NotificationService` (toasts), `LoadingIndicator`,
`EmptyState`, `ErrorState`. Each is a standalone Angular component, OnPush, signal-input-based
(`input()`/`output()`), styled from a small token set analogous to `storefront/src/theme/kala/tokens.scss`
but its own (an admin app is not a storefront brand surface — utilitarian, dense, desktop-first,
per the request's own instruction).

**`DataTable` in particular** deserves an explicit contract up front, since every list screen in
every module depends on it:
```ts
interface DataTableColumn<T> {
  key: string;
  label: string;
  sortable?: boolean;
  render?: (row: T) => string;         // formatting hook, not a template hole
}
input: columns, rows, totalCount, page, pageSize, sortBy, sortDir, loading, selectable
output: pageChange, sortChange, selectionChange
```
Column *visibility* selection (per the Product list requirement) is a `localStorage`-backed
per-user preference layered on top of this, not a server-side concept.

**Routing**: lazy-loaded feature routes exactly like `backofficeRoutes` today, each carrying
`data: { roles: [...] }`, guarded by a permission guard (§H) that generalizes `staffAuthGuard`'s
existing role check into "does this account satisfy this route's requirement," so the guard
mechanism doesn't need to change shape when/if §5.3 introduces finer-grained permissions later.

---

## 5. Open scope decisions

Four real forks, each affecting several sections below. Flagging them together rather than
letting them surface piecemeal module by module.

### 5.1 Catalog Management — do not port CatalogVersion staging

hybris's Catalog/CatalogVersion (Staged vs Online, dual-row duplication per item) was **explicitly
evaluated and rejected** when this schema was designed — the V1 migration's own header says so:
*"SAP pattern dropped: dual Staged/Online row duplication — replaced by status lifecycle + per-store
published flag + revision audit."* `phase1-2-cms-backoffice-search-translation.md` §4 independently
reaches the same conclusion for CMS: *"dropping catalog-version dual-table complexity in favor of a
simpler draft/published flag."* This platform's actual model is `product.status` (`DRAFT` →
`PENDING_APPROVAL` → `ACTIVE` → `ARCHIVED`) + `product_store.visible`/`published_at` — one shared
catalog, per-store visibility, no second "staged" copy of every row to keep in sync or diff.

**Recommendation**: build "Catalog Management" as a *view* over this existing model — a
"publication" screen showing, per store, which products/collections are visible and when they
went live — not a new `Catalog`/`CatalogVersion` entity pair, and not the compare/rollback
machinery Prompt 4 describes. Comparison ("what changed between versions") isn't meaningful when
there's only ever one version; the useful analog here is the *existing* `product_status_history`-
style audit trail (§I), which already answers "who changed what and when" without a version graph.

### 5.2 CMS — genuinely new, size it separately

Nothing in `commerce-platform` today is a CMS: no page/slot/component model, no template concept.
`phase1-2-cms-backoffice-search-translation.md` §3 already has a full target design for this
(Site → Page → Slot → Component, with a generic "flex" component type so new block kinds don't
need a deploy) — reuse *that* rather than re-deriving one, but recognize it as its own project:
new tables, new `cms` Gradle module, new admin screens, new storefront rendering. Wave 5's own
scoping doc lists CMS as one line item among many; in practice it is comparable in size to the
Product module alone. **Recommend deferring CMS to its own follow-up phase**, sequenced after
Product/Category/Order (the modules with existing domains to build screens against), rather than
building it alongside a from-scratch data model in the same pass.

### 5.3 Role vs. permission model

The request asks for "Role Management," "Permission Management," and "fine-grained permissions"
as distinct capabilities. Today: 4 fixed roles (`ADMIN`, `MERCHANDISER`, `INVENTORY`,
`CUSTOMER_SERVICE`), enforced by `hasRole`/`hasAnyRole` in `SecurityConfig` and mirrored in
Angular route `data.roles`. This has been sufficient for every screen built so far and is
genuinely simple to reason about ("who could have done this" — `StaffRoles`'s own javadoc).
Moving to a real permission model (arbitrary named permissions, assignable to roles, roles
assignable to staff, checked per action not per route) is a real schema and security change:
`permission`, `role_permission` tables, a `PermissionService`, `@PreAuthorize` per endpoint
instead of `requestMatchers` per path family, a permission-aware Angular directive
(`*hasPermission="'product:publish'"`) rather than route-level role arrays.

**Recommendation**: keep the 4-role model for this build. Design the Angular permission guard and
directive against an *abstract* `can(action: string): boolean` check from day one (§H) so that if
a real permission table is added later, only the implementation behind `can()` changes — no
screen's guard/directive usage needs to change. Building the full permission CRUD UI now, against
a permission model with no other consumer yet, is exactly the speculative-abstraction case this
project's own conventions warn against.

### 5.4 Repository layout migration

Concrete rename, not a redesign:
```
storefront/                    → apps/storefront/
storefront/src/app/backoffice/ → apps/backoffice/ (new Angular workspace project)
commerce-platform/              → backend/   (optional rename; module names/boundaries unchanged)
```
The backoffice code being extracted (`auth/`, `shell/`, the eight existing feature pages) moves
wholesale into the new project as the seed of `apps/backoffice/src/app/features/*`; nothing in it
is thrown away. `shared/pager/pager.ts` and any other genuinely-shared-with-storefront component
either gets duplicated (cheapest, matches "don't share prematurely") or, if true duplication pain
already exists (it does, mildly, for `PagerComponent`), extracted into a tiny published/linked
package consumed by both apps — a call to make when doing the extraction, not before.

---

## 6. Backend API architecture (E)

Convention already established (`admin.web.SearchIndexAdminController`, `/admin/v1/**`,
role-gated in `SecurityConfig`): every module's admin surface lives in that module's own
`web` package as `Admin*Controller`, under `/admin/v1/{module}/**`, wired into
`SecurityConfig`'s existing `requestMatchers(...).hasAnyRole(...)` list. No API gateway, no
separate admin backend service — same Spring Boot deployable, same `StoreContextHolder` where
store-scoping matters (most admin screens, since this is a multi-store platform).

Response envelope: reuse the existing `AdminPage<T>` shape already returned by Orders/Returns/
Catalog-browse admin endpoints (`{items, page, size, totalCount}`) — do not invent a second
pagination envelope for new modules.

Error shape: this project already standardizes on RFC 7807 `ProblemDetail`
(`error.include-message: never` in `application.yml`, `BusinessException` mapped centrally) —
every new admin endpoint returns the same shape, no bespoke admin error format.

---

## 7. Database relationships (F)

No new cross-cutting schema is needed to *serve* the admin screens for modules with an existing
domain — the admin API reads/writes the same tables the storefront and services already use
(e.g. Product admin writes `product`/`product_variant`/`product_attribute_value`, the same
rows `ProductIndexRepository` reads for search indexing). Net-new tables, scoped to what's
actually missing:

- `staff_audit` — **already exists** (V10), currently write-only from a UI perspective; §I adds
  the read side.
- CMS tables — new, deferred per §5.2.
- Permission/role tables — new, deferred per §5.3.
- Import/export job tracking — new, small (§N).
- Report definitions, if reports become parameterized rather than fixed — new, small, and only
  if §O's simpler read-model approach turns out to be insufficient.

Otherwise: no schema changes are implied by "build a UI for X" when X's domain already has a
schema (Product, Category, Order, Pricing, Inventory, Promotion, Review, Store all qualify).

---

## 8. Authentication/authorization design (G)

Keep and extend the existing staff JWT flow (§0.3):
- `POST /staff/auth/login` → access + refresh token, `typ:"staff"` claim, `roles` claim.
- `StaffAuthStore` (Angular) moves into `apps/backoffice`'s `core/`, unchanged in behavior.
- `staffAuthInterceptor` attaches the bearer token to every `/admin/**` and `/staff/**` call.
- Token lifetime/refresh: already implemented (`RefreshRequest`) — no change needed.
- **New**: the admin app's own base URL/CORS configuration, since it's now a genuinely separate
  origin from the storefront rather than a route inside the same bundle — `SecurityConfig` needs
  a CORS policy permitting the backoffice app's origin(s) for `/admin/**` and `/staff/**` (today
  there's implicitly no cross-origin concern, since both apps are the same bundle).

---

## 9. Permission model (H)

Per §5.3: keep 4 roles, but build the *consumption* side abstractly:
```ts
// core/permission.service.ts
canAccess(routeData: { roles?: string[] }): boolean   // today: role membership check
```
```ts
// a structural directive, usable everywhere without knowing the underlying model
<button *appCan="'product.publish'">Publish</button>
```
`appCan`'s input today maps `'product.publish'` → `hasAnyRole(ADMIN, MERCHANDISER)` via a static
lookup table in one place (`permission.service.ts`), not scattered `*ngIf="role() === 'ADMIN'"`
checks across templates. This is the seam that absorbs a future real permission table without
touching a single template.

---

## 10. Audit model (I)

`staff_audit` (V10) already has the right shape (`StaffAudit.record`/`recordAs`: action, entity
type/id, detail JSON, operator identity + email copy, append-only). Extend its *usage*, not its
schema:
- Every new admin write endpoint calls `StaffAudit.record(...)` — same pattern already used by
  the reindex endpoint and (per the interface's own javadoc) price changes.
- New: `GET /admin/v1/audit` — a filterable read endpoint (by entity type, entity id, operator,
  date range) and an Angular Audit Log screen. This is the one piece of "Audit Logs" that's
  actually missing — the write side is done.

---

## 11. Navigation model (J)

Left sidebar, grouped by domain (matching the request's module list, reordered by daily-use
frequency per R7's own mitigation — catalog/orders/inventory first, reports/settings last),
collapsed-by-default sub-items for modules with sub-screens (e.g. Catalog → Products, Variants,
Categories, Brands, Attributes). Each nav entry's visibility gated by the same `canAccess` check
as its route guard, so a `CUSTOMER_SERVICE` operator never sees a Pricing link they'd be
403'd from anyway — the two must read from one source of truth (the route config's own
`data.roles`), not be maintained as two separate lists that can drift.

Breadcrumbs derived from the active route tree (Angular `ActivatedRoute` ancestry), not
hand-maintained per page.

---

## 12. Search/filter/sort/pagination strategy (K)

Reuse, don't reinvent: this session already built a real faceted-filter system for the storefront
PLP (accordion facets, price range, discount presets, `buildFilterSections`) and a page/size
pagination contract (`AdminPage<T>`/`ProductPage`) already used by three admin pages via
`PagerComponent`. The admin `DataTable` + `FilterPanel` combination is the same shape applied to
admin lists: server-side pagination and sorting always (never client-side sort/filter over a full
table — every list here can be catalog-sized), filters as explicit query params (not a packed
blob), consistent with how `CatalogApi`/`SearchApi` already work. No new pattern to design here —
apply the existing one uniformly across the 20+ new list screens.

---

## 13. File/media management strategy (L)

Current: `product_media`/`media` tables exist, `MediaUrls` resolves storage keys to servable
URLs, but there is no upload flow anywhere in this codebase — the backoffice Catalog page today
only *attaches* a pre-existing `storageKey` (someone already uploaded the file out of band).
**Genuine gap**: an actual upload endpoint (`POST /admin/v1/media` accepting multipart, writing to
whatever `COMMERCE_MEDIA_DIR`/CDN-equivalent backs `MediaUrls` today) and an Angular media-library
browser (grid of thumbnails, drag-to-reorder for a product's gallery, matching the "Media
Management" module and the Product screen's own Media tab). Scope this as real, not deferred —
every apparel product screen needs it on day one.

---

## 14. Bulk operation strategy (M)

New pattern, none exists today. `DataTable`'s `selectable` mode (§D) feeds a selection signal;
bulk actions (publish/unpublish/archive/export) POST the selected id list to a per-module bulk
endpoint (`POST /admin/v1/products/bulk-publish {ids: [...]}`), which processes synchronously for
small selections and, only once real volume demands it, moves to an async job (§N's
job-tracking table doubles as this). Don't build the async path speculatively — start synchronous
with a sane page-size cap (e.g. bulk actions operate on at most one page's worth, 100 rows, at a
time), matching this project's general bias against unbuilt infrastructure.

---

## 15. Import/export strategy (N)

New. CSV export first (every `DataTable` gets a "Export current filter as CSV" action, generated
server-side from the same query the list uses — never a second, drifting query). Import is
higher-risk (validation, partial failure, duplicate SKU handling — `catalog`'s existing
duplicate-SKU constraint already guards this at the DB level) and should follow, scoped initially
to Product bulk-create/update via a template CSV, with a job-tracking table (`import_job`: id,
type, status, row counts, error report) so an operator can see what happened after the fact
rather than the UI needing to hold a synchronous multi-thousand-row request open.

---

## 16. Reporting strategy (O)

Start as **fixed read-model queries**, not a generic report-builder: Sales summary, Inventory
low-stock, Order status funnel, Top products — each a dedicated `admin.web` endpoint over
existing tables (the same "denormalized read side, hand-written SQL" pattern already used by
`CatalogListingRepository`/`StoreDirectory`), rendered by a small set of chart/table components.
A generic parameterized report builder is real scope-creep risk (R7) for a v1 — defer it until a
fixed report actually turns out to be insufficient for a real operational need.

---

## 17. Error handling (P)

Backend: existing RFC 7807 `ProblemDetail` convention, unchanged (§E). Frontend: the requested
`ErrorState` component renders any `ProblemDetail`-shaped HTTP error consistently (title + detail
+ a retry action where the underlying action is idempotent); a global `HttpInterceptor` in
`apps/backoffice/core/` catches 401 (redirect to backoffice login, distinct from the storefront's
own 401 handling) and 403 (render `ErrorState` with the operator's actual role, not a generic
"forbidden," since knowing *why* — "your role is INVENTORY" — is what lets an operator ask the
right person for access, per the existing philosophy of specific error copy over generic ("Errors
explain what went wrong and how to fix it — no apologies, no vagueness").

---

## 18. Validation strategy (Q)

Server is the source of truth (existing pattern — e.g. `ProductFilter`, `SearchQuery` both
self-validate in their compact constructors); Angular forms mirror the same rules for immediate
feedback but never substitute for server validation. Duplicate-SKU, category-cycle
(`category_parent`'s own `CHECK (category_id <> parent_id)` plus a service-level cycle check for
multi-hop cycles in the DAG), and price/discount range checks all already exist as DB constraints
or domain-layer checks — the admin API surfaces their violations as field-level `ProblemDetail`
errors (a `violations: [{field, message}]` extension member, RFC 7807 permits extension members),
and `EntityForm` renders them inline next to the offending field.

---

## 19. Concurrency strategy (R)

`row_version` optimistic locking already exists on every mutable table in this schema (the V1
migration's own stated convention: "audit columns on every mutable business table... row_version
BIGINT... JPA @Version optimistic lock"). Admin write endpoints accept and return the current
`row_version`; a stale write returns 409 with a `ProblemDetail` the `EntityForm` renders as "this
record changed since you loaded it — reload to see the latest" rather than silently overwriting.
No new concurrency mechanism needed — apply what's already there.

---

## 20. Security considerations (S)

- CORS for the now-separate origin (§G).
- `/admin/**` and `/staff/**` never permit-all (already true; extend the existing deny-by-default
  `anyRequest().denyAll()` posture to every new route family as it's added — this is a review
  checklist item per new controller, not a one-time setup).
- Media upload (§L): validate content-type and size server-side, never trust the client's
  declared MIME type; store outside the web root, serve only through `MediaUrls`-resolved paths.
- Audit every write (§I) — already the plan.
- Staff account lockout / rate-limiting on `/staff/auth/login` — check whether this exists today
  (not confirmed in this pass); if not, add it before this app is internet-reachable, since a
  second, separately-deployed admin origin is a second phishing/credential-stuffing target.
- PII in Customer Management (§C): access to customer PII should itself be role-scoped and
  audited at read time, not just at write time — worth a explicit decision when that module is
  built (log "operator X viewed customer Y's PII," not just "operator X edited customer Y").

---

## 21. Testing strategy (T)

Mirrors the existing, already-proven pyramid from this session's own work (payment framework,
PLP filters): backend unit tests for domain logic, `AbstractIntegrationTest`-style Testcontainers
IT tests per new admin endpoint (happy path, validation, authz per role — the existing
`MerchandisingApiIT`/`StaffIdentityIT` pattern of asserting each role against each endpoint is
exactly right and should be the template for every new admin controller), Angular component tests
for `DataTable`/`EntityForm`/the permission directive specifically (shared infrastructure —
bugs there affect every module), and a handful of Playwright/Cypress E2E flows for the highest-
value journeys only (per the original roadmap's own restraint: "critical journeys only") — e.g.
"create a product end-to-end through all tabs and publish it," "process a return through
inspect→refund," not exhaustive per-screen E2E.

---

## 22. Deployment architecture (U)

Two Angular build artifacts (`apps/storefront`, `apps/backoffice`) instead of one, each its own
CI pipeline stage and its own static hosting target (the backoffice app is CSR-only per the
original `migration-angular-architecture.md` plan — "Admin app | CSR only | Internal" — no SSR
needed for an authenticated internal tool with no SEO surface, which also simplifies its
deployment relative to the storefront's SSR requirement). Backend deployment is unchanged — one
Spring Boot artifact, same as today; the backoffice app is just another authenticated client of
it, on its own subdomain (e.g. `admin.kala.example` vs the storefront's public domain), gated at
the network/CDN layer to internal access where that's a real requirement (not assumed here without
confirming it against actual deployment infra, which is out of scope for this repo-level report).

---

## 23. Phased implementation plan

Sequenced by (a) what the user's own Prompt 2/3/4 already asked for, in that order, and (b) R7's
mitigation ("prioritise by daily-use frequency"). Each phase ends with the existing test/build
verification discipline this session has used throughout (compile, full test suite, live smoke
test against real data) before moving on — not a "build everything then test" pass.

| Phase | Scope | Maps to |
|---|---|---|
| **M0** | Repo layout migration (§5.4): extract `apps/backoffice` as its own Angular workspace project, move the 8 existing feature pages + auth + shell wholesale, confirm they still build/run/pass as a standalone app, add CORS. No new capability yet — this is the "separate application" decision made real. | — |
| **M1** | Application shell hardening (§4): `DataTable`, `FilterPanel`, `EntityForm`, `ConfirmationDialog`, `NotificationService`, `LoadingIndicator`, `EmptyState`, `ErrorState`, the `canAccess`/`appCan` permission seam, navigation/breadcrumbs. Built and tested against one real screen (migrate the existing Orders page onto the new shared components as the proof) rather than in the abstract. | User's Prompt 2 |
| **M2** | Product Management: full CRUD, lifecycle, tabbed screen, variant generator, media tab (which pulls in §L's upload endpoint — a real dependency, sequence accordingly), bulk actions on the list. The single largest phase; matches the user's own framing ("probably the most important module"). | User's Prompt 3 |
| **M3** | Category tree + the re-scoped Catalog/publication view (§5.1) + Brand + Attribute management. | User's Prompt 4, re-scoped per §5.1 |
| **M4** | Inventory/Warehouse, Pricing (extend), Store management (surfaces the V19 store fields), System Configuration. | — |
| **M5** | Order/Payment/Shipping/Returns (extend existing, add Payment + Shipping which are net-new), Customer Management + Groups. | — |
| **M6** | Promotion + Voucher (net-new admin UI over the existing `promotion` domain), Review (extend), Search management (extend — synonyms/merchandising). | — |
| **M7** | Audit log UI (§I), Reports (§O, fixed set), Notification management. | — |
| **M8 (separate track, own sequencing)** | CMS (§5.2) — treated as its own project once M2–M7 are stable, not interleaved with them. | — |
| **Deferred pending explicit ask** | Fine-grained Permission/Role management UI (§5.3), Import (§N — export ships in M2+ incrementally, per-module, as each list screen is built). | — |

Nothing in M0–M7 requires a decision this report hasn't already made; M8 and the deferred items
are the only places genuinely waiting on your sign-off before scoping further.

---

## 24. Decisions needed before Prompt 2 proceeds

1. Confirm or override each row in §0's conflict table (signals vs NgRx, custom components vs
   Material, staff JWT vs OIDC, no Kafka/Redis, keep the modular monolith).
2. Confirm §5.1 (no CatalogVersion staging — publication view over the existing status/visibility
   model instead).
3. Confirm §5.3 (keep 4 roles now; build the abstract permission seam; defer real permission
   tables).
4. Confirm §5.4's literal folder rename, and whether `commerce-platform/` also renames to
   `backend/` or keeps its current name (module boundaries are unaffected either way).
5. Confirm CMS (§5.2, M8) is genuinely deferred rather than expected alongside M2–M7.
