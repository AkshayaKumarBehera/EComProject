# Brief Reconciliation, Gap Map & Revised Design Decisions
## Aligning the delivered architecture to the restated B2C fashion brief

Supersedes conflicting decisions in [Wave-1 design spikes](migration-wave1-design-spikes.md) and extends the [Phase 4 ERD](migration-phase4-erd.md). Read this before the earlier documents where they disagree.

---

## 1. Verified source reality — three corrections to the brief

Everything below was checked against disk, not assumed.

### 1.1 Backend modules — brief is accurate ✅

All nine named modules are present: `platform`, `base-commerce`, `base-accelerator`, `core-accelerator`, `b2c-accelerator`, `b2c-accelerator-addons`, `coupon`, `marketplace`, `promotion-engine`, `rule-engine`. Consistent with the 407-extension OOTB inventory already delivered (`bin/custom` excluded per your instruction).

### 1.2 Frontend versions — brief is wrong ❌

| Brief states | Actually on disk | Delta |
|---|---|---|
| Angular 17 | **Angular 21.2.1** | 4 major versions |
| Spartacus 2211.19 | **Spartacus 221121.11.0** | different release line |
| NgRx 17 | **NgRx 21.0.1** | 4 major versions |
| — | RxJS 7.8, TypeScript 5.9.3 | — |

This matters: Angular 21 means standalone components, signals, and the modern control-flow syntax are available — so the target Angular architecture should be **standalone + signals**, not the NgModule-based patterns an Angular 17 assumption would produce.

### 1.3 NgRx is a dependency but carries no custom state ⚠️

`@ngrx/store`, `effects`, `router-store` are declared — but the app contains **zero** custom `.actions.ts` / `.reducer.ts` / `.effects.ts` / `.selectors.ts` files. NgRx is present solely because Spartacus uses it internally. There is no custom NgRx state layer to migrate. The target should make a deliberate, fresh choice on state management rather than inheriting an assumption.

### 1.4 The only frontend is B2B — not a B2C migration source ⚠️

`js-storefront/daimlerstore` (630 `.ts` files · 168 components · 79 services · 43 modules · 10 guards). Its feature folders are `dealer`, `vin`, `multi-vin-coverages`, `quotes`, `partspro`, `showcase`. Enabled Spartacus libraries include `organization/*` (administration, order-approval, unit-order, account-summary), `quote`, `asm`, `cart/import-export`, `cart/quick-order`.

**Consequence:** per your own rule ("It is NOT a Daimler/DTNA B2B platform; do not introduce Daimler-specific concepts"), most of this frontend is DROP, not migrate. It is a reference for *framework-level* patterns — Spartacus configuration, OCC interceptors, site-context, auth, CMS component mapping, i18n — and for nothing else.

Two specifics worth naming:
- **`@spartacus/product/variants` is present** — the size/colour variant selector UX is a genuine, reusable reference.
- **`@spartacus/pickup-in-store` is absent** — yet this brief requires store pickup. That capability is **net-new build, not migration.**

### 1.5 The `apparelstore` module is an empty stub ⚠️

`b2c-accelerator/apparelstore/resources/apparelstore-items.xml` is **40 lines** of SAP boilerplate containing `myExampleInitialStringField` and `myExampleBooleanField`. There is no `ApparelSizeVariantProduct`, no `ApparelStyleVariantProduct`, no apparel sample data.

**Consequence:** there is no out-of-the-box apparel model in this repository to migrate. The apparel catalog must be *designed* (§4), and the schema-less variant model already chosen (`variant_axis` / `variant_axis_value`) remains the correct foundation — it just needs apparel-specific enrichment.

---

## 2. The 24 deliverables — status

| # | Deliverable | Status | Where |
|---|---|---|---|
| 1 | Repository inventory | ✅ Done | `phase1-full-extension-registry.md` (407 ext, 39 groups) |
| 2 | Extension dependency graph | ✅ Done | discovery §3 |
| 3 | ItemType inventory | 🟡 Partial | counts per extension; **no per-itemtype catalog** |
| 4 | Spring bean inventory | 🟡 Partial | counts only |
| 5 | Java service inventory | 🟡 Partial | key services named in deep-dives, not exhaustive |
| 6 | **OCC API inventory** | ❌ Missing | — |
| 7 | Promotion condition inventory | 🟡 Partial | named in discovery §5.1.3; not impex-exhaustive |
| 8 | Promotion action inventory | 🟡 Partial | same |
| 9 | Rule engine inventory | ✅ Done | discovery §5.1 |
| 10 | Voucher inventory | ✅ Done | discovery §5.1.4 + coverage audit §4 |
| 11 | **Frontend feature inventory** | ❌ Missing | recon started §1.4 |
| 12 | Target bounded-context architecture | 🟡 Partial | domain map §2; needs restating in your 20-module form |
| 13 | PostgreSQL ERD | ✅ Done | 108 tables — **needs revision** (§3) |
| 14 | Promotion/rule-engine ERD | ✅ Done | ERD §8 — **needs revision** (§5) |
| 15 | Voucher ERD | ✅ Done | ERD §9 |
| 16 | Catalog/product ERD | ✅ Done | ERD §5 — **needs apparel enrichment** (§4) |
| 17 | Cart/order ERD | ✅ Done | ERD §10 |
| 18 | **REST API specification** | ❌ Missing | — |
| 19 | **Angular architecture** | ❌ Missing | — |
| 20 | SAP → Spring Boot mapping | ✅ Done | discovery §4–§5 |
| 21 | **Spartacus → Angular mapping** | ❌ Missing | — |
| 22 | Data migration mapping | ✅ Done | coverage audit — *note: no runtime data migrates* |
| 23 | Testing strategy | ✅ Done | roadmap §6 + `promotion-scenario-suite.feature` |
| 24 | Migration roadmap | ✅ Done | `migration-phase9-10-build-roadmap.md` |

**13 done · 6 partial · 5 missing.**

---

## 3. Contradictions with delivered decisions — and how I'm resolving them

Five items in this brief conflict with decisions already documented. The brief is the newer, authoritative statement, so I'm revising — but recording each reversal so the change is deliberate and traceable.

| # | Brief requires | Prior decision | Resolution |
|---|---|---|---|
| C1 | **Store pickup** + **store inventory** | Spike A-7: *"No for v1. Warehouse pool only."* BOPIS explicitly deferred | **REVERSED.** Modelled in §6. This is the most consequential change — it adds store-level stock accuracy, a pickup fulfilment path, and a new frontend flow. |
| C2 | **Reviews** (module + capability) | Absent from the ERD entirely | **ADDED** (§6) |
| C3 | **Notification** module | Absent from the ERD | **ADDED** (§6) |
| C4 | `RuleCompiler → CompiledRule → RuleRuntime` | *"no compile step at all — a lightweight interpreter"* | **RECONCILED, not reversed** (§5). The abstraction is adopted; Drools still excluded. |
| C5 | **Rule templates** | *"🚫 for v1 — authoring convenience"* | **REVERSED.** Added as `promotion_template`. |

Plus one item where the brief and prior work **agree**, worth confirming explicitly:

- **Marketplace:** you instruct "if single-owner/multi-store, do not introduce Seller/Commission/Payout." You confirmed single-seller earlier. The `marketplace` module (7 extensions) is present in source and is **correctly excluded**. No change.

---

## 4. Revised apparel catalog model

The brief lists sixteen apparel concepts. Treating them uniformly — all as columns, or all as EAV — would be wrong in both directions. They divide into three tiers by *how they are queried*, not by what they describe.

### Tier 1 — Variant dimensions (drive SKU identity)

**Size · Color**

Already modelled: `variant_axis` / `variant_axis_value` / `product_variant_axis_value`. Adding a third axis (e.g. length for trousers) stays a data change. No schema change needed.

### Tier 2 — Structural attributes (first-class columns/FKs on `product`)

**Brand · Collection · Gender · AgeGroup · Season**

These are low-cardinality, appear in nearly every catalog query, drive navigation, URLs, merchandising rules and promotion targeting. Putting them in EAV would make every PLP query pay an extra join for values that are effectively part of the product's identity.

- `brand` — exists ✅
- `collection` — **new** (Summer '26, Festive Edit). Distinct from category: category is *taxonomy* ("Women > Dresses"), collection is *merchandising grouping*, typically seasonal or campaign-linked, and a product belongs to many.
- `gender`, `age_group`, `season` — **new** columns on `product`, constrained enums

### Tier 3 — Descriptive facets (EAV via attribute templates)

**Fabric · Material · Pattern · Fit · Occasion · Style · CareInstruction**

High-cardinality, category-varying (a saree's fabric vocabulary differs from a sneaker's material), used for faceted filtering and PDP spec tables. This is exactly what the `attribute_definition` / `category_attribute` / `product_attribute_value` model exists for — and the same rows already feed search facets, so there is one source of truth.

**Required addition:** a **seeded standard apparel attribute catalog** so these are guaranteed present and consistently coded, rather than left to whoever configures the system first. That seed becomes a Wave-1 deliverable.

### Why not make Tier 3 first-class too?

Because the set is open-ended and category-dependent. "Sleeve length" matters for tops and is meaningless for footwear; "heel height" is the reverse. Hard-coding them produces a wide sparse table and a schema migration every time merchandising invents an attribute — precisely the rigidity the schema-less variant decision was made to avoid.

---

## 5. Rule engine — reconciling the compiler abstraction (C4)

Your target chain is:

```
Promotion → PromotionRule → ConditionTree → ConditionDefinitions → ConditionParameters
  → RuleTranslator → RuleCompiler → CompiledRule → RuleRuntime → FactContext
  → ActionExecutor → PromotionResult
```

My prior design collapsed compilation entirely. That was an over-simplification, and the brief is right to want the abstraction — it is what keeps Drools optional and the domain clean. **Reconciled design:**

| Your abstraction | Target implementation | Persisted? |
|---|---|---|
| `PromotionRule` | `promotion` row (authored) | ✅ table |
| `ConditionTree` | `promotion.conditions` JSONB (nested AND/OR/NOT preserved natively) | ✅ column |
| `ConditionDefinition` / `Parameter` | `rule_condition_definition` + `parameter_schema` | ✅ table |
| `RuleTranslator` | Spring strategy per definition code → produces an executable node | code |
| `RuleCompiler` | Walks the tree via translators → validated, optimised executable plan | code |
| `CompiledRule` | The executable plan — **cached**, keyed by `(promotion_id, version)` | ✅ `promotion_compiled_rule` (warm start + publish audit) |
| `RuleRuntime` | Evaluates a `CompiledRule` against a `FactContext` | code |
| `FactContext` | `PromotionFactContext` (§5.1) | transient |
| `ConditionEvaluator` / `ActionExecutor` | Strategy registries keyed by definition code | code |
| `PromotionResult` | `promotion_result` + applied actions + consumed entries | ✅ tables |

**Key point:** "compile" here means *JSON condition tree → validated executable plan*, not *→ DRL text*. The plan is a cache artifact rebuilt on publish, not a source of truth. This satisfies the brief's architecture, gives real benefits (validate-at-publish instead of at-evaluation, plus warm start), and keeps the domain free of any Drools type — with Drools available later as a `RuleRuntime` adapter if rule volume ever justifies Rete.

### 5.1 PromotionFactContext

Per your instruction to reproduce **business facts, not SAP RAO classes**:

```
PromotionFactContext
  cart / order        lines, quantities, unit & line totals, currency, subtotal
  customer            id, segments, order count, lifetime spend, isNewCustomer
  product / variant    per line: product, variant, brand, collection,
                       gender, ageGroup, season, category paths, attributes
  store               storeId, channel
  currency
  deliveryMode        selected mode + cost
  campaign            active campaign codes
  vouchers            applied coupon codes (resolved, validated)
  evaluationTime
  inventory           availability per line (only where a condition needs it)
```

Assembled by `RuleFactProvider` implementations — one per source aggregate, mirroring the RAO-provider pattern's *shape* without importing its classes. Note that `orderCount`, `lifetimeSpend` and `isNewCustomer` are present specifically to support the voucher restrictions in §7.

---

## 6. New capabilities to model (C1, C2, C3, C5)

### 6.1 Store pickup & store inventory — the significant one

The cleanest model avoids inventing a parallel hierarchy:

- **`store` stays the sales channel / storefront brand** (what it means today in the schema).
- **A physical retail outlet is a `warehouse` with `warehouse_type = 'RETAIL_STORE'`** plus address, geo-coordinates and `pickup_enabled`. This is deliberate: stock, reservations and the movement ledger then work identically for a DC and a shop floor — one inventory model, not two.
- `store_warehouse` already links channel → fulfilment location with priority; pickup locations reuse it.
- `customer_order` gains `fulfilment_type (DELIVERY | PICKUP)` and `pickup_warehouse_id`.
- `consignment` already carries `warehouse_id`, so a pickup consignment needs only new statuses (`READY_FOR_PICKUP`, `PICKED_UP`).

**Cost of this reversal, stated honestly:** store-level stock accuracy is an operational problem, not a schema problem. Shop-floor counts drift; overselling a pickup order is a worse customer experience than overselling a delivery. Mitigations: per-location `safety_stock` (already in the schema) and store-level reconciliation via `stock_movement`. This also adds a pickup fulfilment path in Wave 2 and a store-selector + pickup flow in the Angular build.

### 6.2 Reviews

`product_review` (rating, title, body, verified-purchase flag, moderation status), `review_media` (photo reviews are near-universal in Indian fashion), `review_vote` (helpfulness). Aggregate rating denormalised onto `product` for PLP sorting.

Moderation is mandatory, not optional — user-generated content on a public storefront needs a review queue in the admin app.

### 6.3 Notifications

`notification_template` (per channel, per locale, per store), `notification_preference` (per customer, per channel — needed for DPDP consent), `notification_log` (delivery audit). Channels: EMAIL, SMS, WHATSAPP, PUSH — WhatsApp being effectively mandatory for Indian commerce.

### 6.4 Rule templates

`promotion_template` — same JSONB condition/action shape as `promotion`, used to seed new promotions in the rule builder.

---

## 7. Voucher naming — explicit mapping

The brief names `Voucher`, `VoucherCode`, `SerialVoucher`, `PromotionVoucher`, `VoucherRestriction`, `VoucherRedemption`, `OrderVoucher`. The delivered schema uses coupon terminology, because in SAP 2211 the `voucher` extension is **dead at runtime** — bean-aliased away by `couponservices` (established in discovery §5.1.4). Capability mapping, so nothing appears lost:

| Brief concept | Target |
|---|---|
| Voucher | `coupon` |
| VoucherCode | `coupon.code` (single) / `coupon_generated_batch` (multi, signature-verified) |
| SerialVoucher | `coupon.coupon_type = 'MULTI_CODE'` |
| PromotionVoucher | `coupon.coupon_type = 'SINGLE_CODE'` |
| VoucherRestriction | Rule conditions on the gated promotion |
| VoucherRedemption | `coupon_redemption` |
| OrderVoucher | `order_coupon` (+ `cart_coupon` pre-placement) |

**Restrictions as seeded condition definitions** — required so the listed restriction set is genuinely supported: `qualifying_products`, `qualifying_categories`, `qualifying_quantity`, `cart_total_minimum`, `date_range`, `target_customers`, `target_segments`, `is_new_customer`, `customer_order_count`, `customer_lifetime_spend`, plus the free-shipping action. The last three are why `PromotionFactContext` carries those customer facts.

---

## 8. Target module map

Your 20 modules against the delivered schema:

| Module | Schema coverage | Note |
|---|---|---|
| catalog · product · category | ✅ | + apparel enrichment (§4) |
| store | ✅ | + retail-store/pickup semantics (§6.1) |
| inventory | ✅ | + store-level stock (§6.1) |
| pricing | ✅ | price book + tax |
| promotion | ✅ | + compiled rule + templates (§5) |
| voucher | ✅ | coupon model (§7) |
| customer | ✅ | + verification tokens |
| cart · checkout · order | ✅ | + pickup fulfilment type |
| payment · shipping | ✅ | delivery modes, consignments |
| return | ✅ | full lifecycle from spike B |
| wishlist | ✅ | — |
| **review** | ❌ → §6.2 | new |
| search | ✅ | config tables; index in ES |
| content | ✅ | CMS page/slot/component |
| **notification** | ❌ → §6.3 | new |

Modular monolith with enforced module boundaries — no microservice extraction at launch, consistent with your instruction.

---

## 9. What I propose to do next, in order

1. **Schema V2** — apply §4, §5, §6: apparel tiers, `collection`, `promotion_compiled_rule`, `promotion_template`, retail-store/pickup, reviews, notifications. *(~15 tables; validated as before.)*
2. **Deliverable 6 — OCC API inventory** and **11 — frontend feature inventory**, from the Spartacus app and `commercewebservices`.
3. **Deliverables 7/8 — exhaustive promotion condition & action inventory**, parsed from the `essentialdata-definitions*.impex` seed files (the discovery already established these are *not* discoverable from `items.xml` alone).
4. **Deliverables 3/4/5 — ItemType, Spring bean, Java service inventories** at per-item granularity.
5. **Deliverables 18/19/21 — REST API spec, Angular architecture, Spartacus→Angular mapping.**

Two things I'd flag before proceeding:

- **C1 (store pickup) is the one reversal worth a second look.** It is legitimate and I've modelled it, but it materially expands Wave 1 (store-level inventory) and Wave 2 (pickup fulfilment) and adds a frontend flow with no Spartacus reference to copy. If it's a phase-2 ambition rather than a launch requirement, saying so now saves real effort.
- **The Angular target should be standalone + signals** given Angular 21 on disk, not the NgModule patterns an Angular 17 assumption implies. I'll design deliverable 19 that way unless told otherwise.
