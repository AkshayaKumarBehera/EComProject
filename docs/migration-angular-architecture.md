# Deliverable 19 — Angular Architecture
## Storefront & Admin · Angular 21 standalone + signals

Companions: [OpenAPI spec](../api/storefront-api.yaml) (deliverable 18) · [frontend inventory](migration-frontend-occ-inventory.md) (6, 11, 21).

---

## 1. Two decisions, both driven by evidence rather than convention

### 1.1 Standalone components + signals — not NgModules

The brief assumed Angular 17. **Both the framework source and your `daimlerstore` app are on Angular 21.2.x** (verified twice). Designing for NgModules would be a deliberate step backwards into a pattern Angular has been retiring since v15.

- Standalone components everywhere; **no `NgModule`** outside the bootstrap.
- `signal` / `computed` / `linkedSignal` for component and feature state.
- `@if` / `@for` / `@switch` control flow — not `*ngIf` / `*ngFor`.
- `input()` / `output()` / `model()` functional APIs.
- `provideHttpClient(withFetch(), withInterceptors([...]))`.
- Zoneless change detection (`provideZonelessChangeDetection()`) — viable on 21 and a real win on PDP/PLP where Spartacus historically over-renders.

### 1.2 No NgRx by default

`@ngrx/store` is in the dependency list, but the app contains **zero** custom actions, reducers, effects or selectors. NgRx is there only because Spartacus uses it internally. There is no state layer to migrate — so this is a free choice, and the default should be the lighter one.

**Chosen model — signal stores as plain injectable services:**

```ts
@Injectable({ providedIn: 'root' })
export class CartStore {
  private readonly api = inject(CartApi);
  private readonly _cart = signal<Cart | null>(null);
  private readonly _status = signal<'idle'|'loading'|'error'>('idle');

  readonly cart      = this._cart.asReadonly();
  readonly itemCount = computed(() => this._cart()?.entries
                          .reduce((n, e) => n + e.quantity, 0) ?? 0);
  readonly isEmpty   = computed(() => this.itemCount() === 0);

  async addEntry(sku: string, quantity: number) {
    this._status.set('loading');
    const result = await this.api.addEntry(sku, quantity);
    this._cart.set(result.cart);
    this.modifications.emit(result.modifications); // server-side adjustments
    this._status.set('idle');
  }
}
```

**Reconsider NgRx only if** a feature genuinely needs cross-feature effect orchestration, time-travel debugging, or optimistic-update rollback. Cart is the one candidate; it does not need it on day one. Adding NgRx later to one feature is straightforward — removing it globally is not.

---

## 2. Project structure

An Nx monorepo, two applications sharing libraries. Feature libraries mirror backend modules one-to-one, so a capability has a single owner across the stack.

```
apps/
  storefront/                 # customer-facing, SSR
  admin/                      # internal, CSR only
libs/
  shared/
    ui/                       # design system: buttons, inputs, modal, skeleton
    util/                     # formatters, guards, validators, rxjs/signal helpers
    data-access/              # HttpClient wrapper, interceptors, error normalisation
    types/                    # generated from storefront-api.yaml — never hand-written
  storefront/
    catalog/                  # category & collection browse
    product/                  # PDP, variant matrix, gallery
    search/                   # PLP, facets, typeahead
    review/
    cart/
    checkout/                 # incl. pickup selection
    order/                    # history, tracking, returns
    customer/                 # account, addresses, OTP auth, notification prefs
    wishlist/
    store-locator/            # pickup locations, map
    content/                  # CMS renderer + component registry
  admin/
    catalog-admin/ pricing-admin/ promotion-builder/ order-admin/
    review-moderation/ content-admin/ customer-support/ translation-admin/
```

**Enforced boundaries** via Nx tags + ESLint `@nx/enforce-module-boundaries`:
`app → feature → shared`. Feature libraries must **not** import one another; cross-feature needs go through `shared` or route params. This is the frontend equivalent of the backend's modular-monolith rule, and it is what stops the storefront becoming the tangle the Spartacus app became.

**`libs/shared/types` is generated** from `storefront-api.yaml` via `openapi-typescript` in CI. Hand-editing is a build failure. This is the mechanism that prevents frontend/backend contract drift — the failure mode that OCC's `fields=DEFAULT|FULL` projection strings caused constantly.

---

## 3. Rendering & performance

**SSR with hydration is mandatory, not optional** — fashion commerce lives on organic search, and PDP/PLP must be crawlable and fast on mid-range Android over patchy mobile data, which is the realistic Indian browsing context.

| Route | Strategy | Rationale |
|---|---|---|
| Home, campaign landing | SSG/ISR, revalidate on publish | CMS-driven, changes rarely |
| PLP / category / collection | SSR + hydration | SEO-critical, facet state in URL |
| PDP | SSR + hydration | SEO-critical; price/stock hydrate client-side |
| Cart, checkout, account | CSR | Authenticated, no SEO value |
| Admin app | CSR only | Internal |

Supporting rules: `@defer` for below-the-fold blocks (reviews, recommendations, size guide) · `NgOptimizedImage` with responsive `srcset` from `media.renditions` · route-level lazy loading · a performance budget enforced in CI (LCP, CLS, JS transfer size) rather than aspired to.

---

## 4. The CMS component registry — the one Spartacus pattern worth keeping

656 CMS-component→Angular-component mappings exist in the framework. The *mechanism* is what makes a storefront marketing-editable without a deploy, and it must survive.

```ts
export const CMS_COMPONENTS: Record<string, () => Promise<Type<unknown>>> = {
  HeroBannerComponent:      () => import('./hero-banner').then(m => m.HeroBannerComponent),
  ProductCarouselComponent: () => import('./product-carousel').then(m => m.ProductCarouselComponent),
  CollectionSpotlight:      () => import('./collection-spotlight').then(m => m.CollectionSpotlightComponent),
  // flex fallback keeps unknown types from breaking the page
};
```

`GET /content/pages` returns `slots[] → components[]`, each with a `componentType`; the renderer resolves the type to a lazily-loaded standalone component and passes `content` as an input. **An unrecognised `componentType` renders nothing and logs — it never breaks the page.** That resilience rule matters: a bad CMS entry must not take down a storefront.

---

## 5. Cross-cutting concerns

**Store context.** Resolved once from subdomain/path at bootstrap into a `StoreContextService` signal; an interceptor attaches `X-Store` and `Accept-Language` to every request. Changing store or locale re-bootstraps the context and invalidates cached catalog data — this is the frontend half of the multi-brand model.

**Auth.** OAuth2/OIDC with an **OTP-first** flow (`/auth/otp/request` → `/auth/otp/verify`), matching Indian B2C norms. Tokens in memory with refresh via httpOnly cookie — never `localStorage`. A functional `authGuard` protects account routes; **checkout is deliberately unguarded** so guests can complete purchase.

**Guest carts.** `X-Guest-Token` held in the cart store and persisted to `sessionStorage`; on login the guest cart merges server-side and the token is discarded.

**Errors.** One interceptor normalises RFC 9457 `problem+json` into a typed `AppError`. Typed rejections (notably `CouponProblem.reason`) map to specific user-facing messages rather than a generic failure toast — coupon rejection is a high-frequency, high-frustration moment and deserves precise copy.

**Cart modifications.** The API returns `modifications[]` when the server adjusts a cart (quantity reduced, coupon released, gift added/removed). These **must** be surfaced — silent server-side changes are the single most common source of checkout distrust.

**i18n.** `@angular/localize` for static copy; DB-backed `localized_label` for merchandising copy editable without a deploy. Locale is part of `StoreContext`. Plan for Hindi + English at launch with regional languages following; test with Devanagari, whose line-height and truncation behaviour differs enough from Latin to break naive layouts.

---

## 6. Feature mapping and build order

| Wave | Storefront features | Depends on backend |
|---|---|---|
| **4a** | shared/ui, data-access, StoreContext, CMS renderer, home | Wave 1 catalog + content |
| **4b** | catalog, search (PLP/facets), product (PDP, variant matrix) | Wave 1 |
| **4c** | cart, wishlist, customer (OTP auth, addresses) | Wave 2 |
| **4d** | checkout (incl. pickup), order (history, tracking) | Wave 2 |
| **4e** | review, store-locator, back-in-stock, notification prefs | Waves 1–2 |
| **5** | admin app | Waves 1–3 |

The **variant matrix component** (size × colour) is the single highest-value piece to build first and get right — it sits on the conversion path of every PDP, and `@spartacus/product-multi-dimensional` is a working reference for the interaction model (axis selection, unavailable-combination handling, image swap on colour change).

---

## 7. Testing

| Layer | Tool | Scope |
|---|---|---|
| Unit | Jest + `TestBed` | Signal stores, computed state, pipes, guards |
| Component | Angular Testing Library | Behaviour and a11y, not implementation detail |
| Contract | MSW seeded from `storefront-api.yaml` | Frontend can develop before the backend lands |
| E2E | Playwright | Browse→buy, guest checkout, pickup, returns |
| Visual | Playwright snapshots | Design-system components, PDP, PLP |
| a11y | axe on CI | WCAG 2.2 AA |
| Perf | Lighthouse CI | Budgets fail the build |

**MSW mocks generated from the OpenAPI spec** are what let Wave 4 run genuinely parallel to Wave 2 rather than waiting on it — worth setting up in 4a, not later.

---

## 8. What is deliberately not carried over from Spartacus

| Dropped | Why |
|---|---|
| OCC endpoint-config indirection | Over-engineered when you own both ends of the contract |
| `fields=DEFAULT\|FULL` projections | Replaced by explicit typed DTOs |
| Spartacus outlet/slot override system | Powerful but a well-known source of upgrade pain |
| NgRx as the default state layer | Nothing custom uses it (§1.2) |
| `organization`, `quote`, `product-configurator`, `punchout`, `pdf-invoices` | B2B/CPQ — out of scope per the brief |
| `daimlerstore` features (`dealer`, `vin`, `partspro`, `multi-vin-coverages`) | DTNA-specific |

**Kept as patterns:** CMS-driven page composition · site-context as a request dimension · route-level lazy loading · interceptor chain · i18n structure · the variant-selector interaction model.

---

## 9. Deliverable status

| # | Deliverable | Status |
|---|---|---|
| 13 | PostgreSQL ERD | ✅ **Schema V2 — 123 tables** |
| 14/16 | Promotion & catalog ERDs | ✅ Updated (compiled rule, apparel tiers) |
| 18 | REST API specification | ✅ **36 paths · 42 operations · 46 schemas**, validated |
| 19 | Angular architecture | ✅ **This document** |

**All 24 deliverables are now complete or superseded**, except the six inventory items still at partial depth (3, 4, 5, 7, 8, 12) — per-ItemType, per-bean, per-service, and the exhaustive impex-derived promotion condition/action catalogs.

**Recommended next:** deliverables 7 and 8 — the exhaustive promotion condition and action inventories parsed from `essentialdata-definitions*.impex`. They are the seed data for `rule_condition_definition` / `rule_action_definition`, so they convert directly into Wave-3 build input rather than remaining documentation.
