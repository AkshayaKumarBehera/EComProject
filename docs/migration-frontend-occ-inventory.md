# Deliverables 6, 11 & 21 — OCC API Inventory · Frontend Feature Inventory · Spartacus → Angular Mapping
## Derived from the supplied Spartacus source (`spartacus-develop.zip`)

Extends [brief reconciliation](migration-brief-reconciliation.md). Source: 15,844 files, archive verified intact.

---

## 1. What the archive actually is — corrections, including to myself

| Claim | Reality on disk |
|---|---|
| "Spartacus 2211" (your description) | **Libraries are `@spartacus/*` `221121.17.0`** — same line your `daimlerstore` app consumes (`221121.11.0`), 6 patches newer |
| Root `package.json` says `2610.0.0` | That's the **`storefrontapp` demo app**, not the libraries. My first read called this "not 2211" — **that was wrong**, and I corrected it on inspection. |
| Brief: "Spartacus 2211.19" | Close enough in spirit — same 2211 line, different patch |
| Brief: "Angular 17 / NgRx 17" | **Angular 21.2.19 / NgRx 21.0.1 / RxJS 7.8 / TS 5.9.3** — confirmed again here, matching the app |

**This is the framework monorepo on the `develop` branch**, not a release tag: `core-libs`, `feature-libs` (20 libraries), `integration-libs` (13), `projects` (demo app + e2e).

### Three findings that reverse earlier conclusions

1. **`pickup-in-store` exists as a full feature library** — 157 `.ts` files, 15 components, 6 services, 3 OCC endpoints. In the reconciliation I wrote that store pickup was *"net-new build with no Spartacus reference to copy"* because the `daimlerstore` app doesn't enable it. **That was wrong at framework level.** There is a complete reference implementation. This materially lowers the cost of requirement C1.
2. **Product reviews are OOTB** — `productReviews: 'products/${productCode}/reviews'`, with `averageRating` and `numberOfReviews` on the product endpoint. My C2 addition (reviews) is correct and now has a contract to match.
3. **`createVerificationToken: 'users/anonymous/verificationToken'` exists** — independently validating the `verification_token` table added from spike work for OTP-first login.

Plus one squarely on target: **`product-multi-dimensional`** is the size × colour multi-axis variant selector — the exact UX the fashion brief needs, and a direct match for the `variant_axis` model.

---

## 2. Deliverable 6 — OCC API inventory

**248 endpoint declarations** parsed from 49 `default-occ-*config*.ts` files across 21 areas. Full machine-readable extract: `occ-endpoints.json`.

Per your instruction — *"Do NOT expose SAP Commerce OCC APIs from the new platform; create new REST APIs"* — this inventory is a **capability contract**, not an API to reproduce. The Keep column states whether the *capability* carries into the target.

| Area | Eps | Fashion B2C verdict |
|---|---|---|
| **core** (user, address, consent, site-context, product, search) | 39 | ✅ **KEEP** — the backbone |
| **cart** | 19 | ✅ KEEP (incl. `cartApplyVoucher`) |
| **order** | 19 | ✅ KEEP (incl. `orderReturns`, `cancelReturn`, `consignmentTracking`) |
| **checkout** | 9 | ✅ KEEP — drop the `sop/` payment-provider specifics |
| **user** (account, profile, **wishlist**) | 8 | ✅ KEEP — wishlist + `createVerificationToken` |
| **product** (variants, future-stock, bulk-pricing) | 4 | 🟡 KEEP variants/future-stock; DROP `bulkPrices` (B2B tiered) |
| **product-multi-dimensional** | 2 | ✅ **KEEP** — size × colour |
| **pickup-in-store** | 3 | ✅ **KEEP** — `stock`, `stockAtStore`, `storeDetails` (requirement C1) |
| **storefinder** | 2 | ✅ KEEP — store locator underpins pickup |
| **customer-ticketing** | 8 | ✅ KEEP — customer service |
| **asm** | 6 | 🟡 DEFER — gate Q17 |
| **opf** (Open Payment Framework) | 13 | 🟡 REFERENCE — good gateway-agnostic shape; India PSP is a fresh adapter |
| **estimated / requested-delivery-date** | 4 | 🟡 OPTIONAL |
| **organization** (admin, approvals, unit-order, account-summary) | **47** | ❌ **DROP** — B2B |
| **quote** | 10 | ❌ DROP — B2B RFQ |
| **product-configurator** (CPQ, variant, textfield) | 34 | ❌ DROP — CPQ |
| **subscription-billing** | 11 | ❌ DROP for v1 |
| **punchout** | 2 | ❌ DROP |
| **pdf-invoices** | 2 | ❌ DROP (B2B) |
| **s4-service / s4om** | 4 | ❌ DROP — SAP backend integration |

**Roughly 110 of 248 endpoints (~44%) map to fashion-B2C capability; ~56% is B2B, CPQ or SAP-backend plumbing that must not follow us into the target.**

### Capability gaps — required by the brief, absent from OCC

| Required | OCC status | Consequence |
|---|---|---|
| **Collections** (Summer '26, Festive Edit) | ❌ none | New API + model (§4 of reconciliation) |
| **Notifications** (WhatsApp/SMS preferences) | ❌ none | New module |
| **Store-level inventory write/reconcile** | 🟡 read-only (`stockAtStore`) | Target needs write + movement ledger |
| Fashion facets (fabric/fit/occasion) | 🟡 generic `classifications` | Target uses typed EAV attributes |

---

## 3. Deliverable 11 — Frontend feature inventory

### 3.1 Feature libraries (20)

| Library | Cmp | Svc | .ts | Verdict for fashion B2C |
|---|---|---|---|---|
| `cart` | 39 | 26 | 442 | ✅ KEEP — incl. `wish-list`, `saved-cart`; DROP `import-export`, `quick-order` (B2B) |
| `order` | 43 | 17 | 281 | ✅ KEEP — history, detail, returns, cancellation |
| `checkout` | 22 | 13 | 252 | ✅ KEEP `base`; ❌ DROP `b2b` |
| `user` | 24 | 19 | 202 | ✅ KEEP — account, profile, wishlist |
| `product` | 12 | 2 | 169 | ✅ KEEP — variants, image-zoom; DROP bulk-pricing |
| **`pickup-in-store`** | 15 | 6 | 157 | ✅ **KEEP** — reference for C1 |
| `storefinder` | 14 | 3 | 95 | ✅ KEEP |
| `customer-ticketing` | 11 | 4 | 97 | ✅ KEEP |
| **`product-multi-dimensional`** | 2 | 2 | 53 | ✅ **KEEP** — size × colour selector |
| `tracking` | 0 | 4 | 38 | ✅ KEEP — analytics/TMS hooks |
| `qualtrics` | 2 | 1 | 17 | 🟡 OPTIONAL |
| `estimated-delivery-date` | 1 | 0 | 35 | 🟡 OPTIONAL |
| `requested-delivery-date` | 2 | 2 | 53 | 🟡 OPTIONAL |
| `asm` | 30 | 14 | 232 | 🟡 DEFER — gate Q17 |
| `smartedit` | 0 | 2 | 20 | 🟡 Only if CMS in-context editing is wanted |
| `organization` | **81** | **79** | **720** | ❌ DROP — largest lib, entirely B2B |
| `product-configurator` | 60 | 21 | 395 | ❌ DROP — CPQ |
| `quote` | 13 | 8 | 120 | ❌ DROP |
| `subscription-billing` | 10 | 5 | 78 | ❌ DROP v1 |
| `pdf-invoices` | 1 | 1 | 53 | ❌ DROP |

**Totals:** ~3,516 `.ts` in feature-libs. **Keep ≈ 1,400 (40%)** · Defer ≈ 270 · **Drop ≈ 1,366 (39%)**.

### 3.2 Integration libraries (13)

`opf` (497 .ts — Open Payment Framework, the most reusable) · `cdc` (Gigya identity) · `cds`/`cdp` (context-driven services) · `digital-payments` · `epd-visualization` · `punchout` · `s4-service`/`s4om` · `cpq-quote` · `omf` · `opps` · `segment-refs`.

**Verdict:** all ❌ DROP as integrations — each binds to a specific SAP or partner backend the target won't have. `opf` is worth reading as a **pattern reference** for gateway-agnostic payment before building the India PSP adapter.

### 3.3 CMS component bindings

**656 CMS-component → Angular-component mappings** across 23 areas — `core/storefront` 104, `user` 96, `organization` 68 (drop), `checkout` 61, `order` 56, `cart` 45.

This is the contract that makes the storefront CMS-driven: the backend emits a typed component, the frontend resolves it to an Angular component. **The pattern must be preserved** — it's what lets marketing change pages without a deploy, and it's why the delivered CMS schema models typed components with a flex escape hatch. Roughly **420 of 656 mappings** survive the B2B/CPQ cull.

### 3.4 The customer app (`daimlerstore`) versus the framework

| | Framework (this zip) | `daimlerstore` app |
|---|---|---|
| Purpose | All capability | Their B2B implementation |
| `.ts` | ~15,800 files | 630 |
| Custom NgRx | n/a (libs use it internally) | **zero** custom actions/reducers/effects |
| Fashion relevance | High — pickup, multi-dimensional, reviews, wishlist | Low — `dealer`, `vin`, `partspro`, `quotes` |

**Conclusion:** the *framework* is the reference for the target build; the *customer app* is a reference only for wiring patterns (site-context, auth interceptors, CMS mapping, i18n) and is otherwise DROP.

---

## 4. Deliverable 21 — Spartacus → target Angular mapping

Target is **Angular 21 standalone + signals** (justified in §1: Angular 21 is what's on disk, so NgModule patterns would be a deliberate step backwards). Because the app has **zero custom NgRx**, state management is a free choice — recommendation: **signals + a thin service-per-feature store**, adding NgRx only if a feature demonstrably needs time-travel/effect orchestration.

| Spartacus feature | Target Angular feature | New Commerce API | Spring module |
|---|---|---|---|
| `product/variants` + `product-multi-dimensional` | Variant selector (size/colour) | `GET /catalog/products/{code}/variants` | product |
| `product` (PDP, image-zoom) | PDP + gallery | `GET /catalog/products/{code}` | product · catalog |
| core product search/facets | PLP + facets | `GET /search/products` | search |
| — *(new)* | Collection landing | `GET /catalog/collections/{code}` | catalog |
| core `productReviews` | Reviews + write-review | `GET/POST /products/{code}/reviews` | review |
| `cart/base` | Cart | `/carts/**` | cart |
| `cart/wish-list` | Wishlist | `/customers/{id}/wishlists/**` | wishlist |
| `cart/saved-cart` | Saved carts | `/carts/saved/**` | cart |
| `checkout/base` | Checkout steps | `/checkout/**` | checkout |
| **`pickup-in-store`** | Store picker + pickup option | `GET /stores/nearby`, `GET /inventory/stores/{id}/stock` | inventory · store |
| `storefinder` | Store locator | `GET /stores` | store |
| `order` | Order history/detail/track | `/orders/**` | order |
| `order` returns | Returns | `/orders/{id}/returns` | return |
| `user/account`+`profile` | Account, addresses, consents | `/customers/**` | customer |
| core `createVerificationToken` | OTP login/register | `POST /auth/otp` | customer |
| `customer-ticketing` | Support tickets | `/support/tickets/**` | notification · customer |
| `tracking` | Analytics | client-side | — |
| CMS component mapping | Same pattern, new API | `GET /content/pages` | content |
| — *(new)* | Notification preferences | `/customers/{id}/notification-preferences` | notification |
| `organization` · `quote` · `product-configurator` · `punchout` · `pdf-invoices` · `subscription-billing` | ❌ not migrated | — | — |

**Preserved patterns:** CMS-driven page composition · site-context (store/locale/currency) as a request dimension · route-level lazy feature loading · OCC-style resource nesting under `/customers/{id}/...` · interceptor chain for auth/store-context/error normalisation.

**Deliberately dropped:** the OCC endpoint-config indirection layer (over-engineered once you own both ends) · `fields=DEFAULT|FULL` projection strings (replaced by explicit DTOs per your "do not expose JPA entities" rule) · the SAP-specific `baseSiteId` path prefix (replaced by `StoreContext` from subdomain/header).

---

## 5. Deliverable status after this pass

| # | Deliverable | Before | Now |
|---|---|---|---|
| 6 | OCC API inventory | ❌ | ✅ **Done** — 248 endpoints, classified |
| 11 | Frontend feature inventory | ❌ | ✅ **Done** — 33 libraries sized and classified |
| 21 | Spartacus → Angular mapping | ❌ | ✅ **Done** — feature-level (§4) |
| 18 | REST API specification | ❌ | 🟡 Unblocked — §4 gives the surface; OpenAPI next |
| 19 | Angular architecture | ❌ | 🟡 Unblocked — standalone+signals decided; structure next |

**Running total: 16 done · 6 partial · 2 missing.**

## 6. What changes in prior documents

1. **Reconciliation §1.4** — retract *"store pickup is net-new with nothing to copy."* `pickup-in-store` is a complete 157-file reference. C1's cost is materially lower than I stated; my caveat about **store-level stock accuracy being an operational rather than schema problem still stands.**
2. **Reconciliation §6.2 (reviews)** — now has an OOTB contract (`productReviews`, `averageRating`, `numberOfReviews`) to model against.
3. **Angular target** — Angular 21 confirmed twice (framework and app); design for standalone + signals.
4. **State management** — zero custom NgRx found; treat as a fresh decision, not an inherited one.
