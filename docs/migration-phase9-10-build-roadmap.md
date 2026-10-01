# Deliverables I & J — Build Roadmap & Implementation Plan
## Multi-store fashion-commerce platform · Spring Boot 3 / Java 21 / PostgreSQL / Angular

Final document in the series. Companions:
[Phase 1+2 discovery](migration-phase1-2-discovery.md) ·
[Phase 4 ERD](migration-phase4-erd.md) ·
[Target schema DDL](../sql/migration-phase4-target-schema.sql) ·
[Coverage audit](migration-phase4-coverage-audit.md)

---

## 0. Scope note: why this is a *build* roadmap, not a data-migration roadmap

Your master prompt's Phase 9 asks for source→target data mapping and transformation strategy. That phase does not apply literally here, and it's worth being explicit about why rather than inventing work:

**No source data migrates.** The analysed system sells truck parts to a dealer network; the target sells fashion to Indian consumers. There is no product, customer, order, price, or promotion record in the source worth carrying across. What migrated was *architectural knowledge* — which is exactly what the preceding four documents captured.

So deliverable I becomes: **in what order do we build the target, and how do we know each piece is complete?** Deliverable J is the execution plan for that order. Phase 10's test strategy is folded into each wave rather than bolted on at the end (§6).

The one genuine data-migration concern that *does* exist is **seed/reference data** — locales, currencies, stores, tax classes, the rule-definition catalog, attribute templates. That's authored fresh, not migrated, and it's scheduled explicitly in Wave 0 and Wave 3.

---

## 1. Decisions now ratified

These were working defaults in the ERD; you've confirmed them, so they're now constraints the plan is built on:

| Decision | Ratified as | Consequence for the build |
|---|---|---|
| Multi-store shape | **Multi-brand on shared infrastructure** | No ERD rework. `store_id` scoping throughout; shared master catalog with per-store overlays. A request-scoped `StoreContext` is Wave 0 foundation work. |
| Variant granularity | Variant = full SKU | Inventory and pricing are SKU-level from day one |
| Attribute templates | Scoped per category | `category_attribute` drives PDP specs *and* search facets from one source |
| Staged/live pipeline | **Not** reproduced | Status lifecycle + `published_at`. Removes the single largest complexity source in the source system. |
| B2B | Reserved, not built | `organization_id` nullable, `AWAITING_APPROVAL` slot exists; no org/approval engine in v1 |
| Guest checkout | Supported | Nullable customer FK + secure lookup token |
| Marketplace | Single-seller | No vendor/commission tables; additive if it changes |
| Fulfilment saga | Persisted state machine | `fulfilment_process` + `process_event_inbox`, not an external orchestrator |

## 2. Decision gates still open — and exactly what each one blocks

The roadmap is sequenced so these can be answered *just in time* rather than all up front. Each must be settled before its wave starts, not before the project starts.

| # | Open decision | Blocks | Decide by |
|---|---|---|---|
| Q3 | **Which Indian PSP** (Razorpay / PayU / Cashfree / PhonePe / aggregator) | Payment integration; whether auth+capture stay staged or collapse (UPI/wallets collapse them, which materially simplifies the saga) | Start of Wave 2 |
| Q16a | **Search backend** (Elasticsearch / OpenSearch / managed) | Index mapping design, facet implementation | Start of Wave 4 |
| Q16b | **CMS component model** — strongly-typed components vs. flex/JSON-schema | CMS authoring API shape and admin UI complexity | Start of Wave 4 |
| Q9 | **Saga durability depth** — is `fulfilment_process` + inbox sufficient, or does a workflow engine (Temporal/Camunda) earn its keep? | Order fulfilment implementation | Mid Wave 2 (after the first end-to-end order flows) |
| Q10 | **Multi-warehouse split shipment** at launch? | Consignment complexity; `SplitBy*` strategy work | Start of Wave 2 |
| Q12 | **Returns policy detail** — window, QC gates, refund triggers, exchange vs. refund | Return state machine; interacts with order status | Wave 2 design, Wave 5 build |
| Q17 | **Assisted service in v1?** | Whether Wave 5 includes agent impersonation | Start of Wave 5 |
| — | **Inventory depth** — ATP, safety stock, backorder, store-level stock | Inventory context scope | Start of Wave 1 (design spike) |

**Two of these deserve a dedicated design spike, not just an answer:** Inventory (flagged in Phase 1+2 as the one context never deep-dived) and Returns (never deep-dived, and high-volume in Indian fashion — return rates of 25–40% are normal, which makes returns a first-class flow, not an edge case).

---

## 3. Build sequence

Derived from the dependency graph (§3 of the discovery doc). The shape is: **one foundation wave, one root wave, then parallel tracks that converge.**

```mermaid
gantt
    title Build sequence (relative, not calendar-bound)
    dateFormat X
    axisFormat %s
    section Foundation
    W0 Platform foundations           :w0, 0, 2
    section Root
    W1 Catalog · Pricing · Inventory  :w1, after w0, 4
    section Parallel tracks
    W2 Cart→Checkout→Order→Payment    :w2, after w1, 6
    W3 Promotions · Coupons           :w3, after w2, 3
    W4 Search · CMS · Storefront      :w4, after w1, 6
    section Convergence
    W5 Admin · CS · i18n · Returns    :w5, after w3, 4
    W6 Hardening · Launch             :w6, after w5, 2
```

**The critical path is W0 → W1 → W2 → W3 → W5.** Wave 4 (search/CMS/storefront) runs parallel to W2/W3 once catalog exists — that parallelism is the main lever on total duration, and it's why Wave 1 must not slip.

**Sizing caveat:** durations above are *relative*. Absolute calendar time depends on team shape (§7). With the reference team, the critical path is roughly 5–7 months to a launchable v1; with a single squad, closer to 11–13 months because the parallel tracks serialize.

---

## 4. Wave detail

Each wave lists **scope**, a **capability-parity checklist** (derived from mechanisms actually found in the SAP analysis — this is what "done" means), **exit criteria**, and **risks**.

### Wave 0 — Platform foundations

*Nothing else can start cleanly without this. Resist the urge to skip it.*

**Scope**
- Repo and module structure (Gradle/Maven multi-module, one module per bounded context, enforced dependency direction)
- Flyway V1 from the delivered DDL; migration conventions
- Base entity conventions: UUID PKs, `created_at`/`updated_at`, `@Version` optimistic locking, soft-delete policy
- **`StoreContext`** — request-scoped store/locale/currency resolution from subdomain or header, propagated to every service call (this is load-bearing for multi-brand)
- Global error model (RFC 7807 problem+json), exception handling, validation conventions
- OpenAPI generation + API design conventions doc
- Security baseline: OAuth2/OIDC resource server, scopes, method security
- Observability: structured logging with store/correlation IDs, Micrometer, health checks
- Testcontainers harness (PostgreSQL + Redis + Kafka) and the base test classes every squad will extend
- CI/CD pipeline, environments, Docker images, K8s manifests
- Reference seed data: `locale`, `currency`, `store`, `store_locale`, `store_currency`

**Capability-parity checklist**
- [ ] Store context resolves per request and is available to every layer without being threaded manually
- [ ] A new bounded-context module can be created from a template in under an hour
- [ ] Integration test spins up PG+Redis+Kafka and runs green in CI
- [ ] Flyway migration runs clean from empty database to full 107-table schema

**Exit criteria** — a trivial "hello store" endpoint deploys through the full pipeline to a live environment, store-scoped, authenticated, traced, with a passing integration test.

**Risks** — under-investing here is the classic failure mode; every shortcut taken in Wave 0 gets paid for five times over in Waves 1–5.

---

### Wave 1 — Catalog · Pricing · Inventory *(the root)*

*Everything downstream reads from this. Highest leverage wave in the plan.*

**Scope**
- Category tree (DAG, multi-parent, ordered) + translations
- Product (style) + variants (SKU) + variant axes/values, data-driven
- Attribute definitions, category-scoped templates, typed EAV values, enum options
- Media + renditions, product/category media galleries
- Product references (cross-sell / complete-the-look)
- Price book: SKU / style / group targeting, segment, store, currency, date ranges, MRP
- Tax classes, GST rates with value thresholds, HSN
- Inventory core: warehouses, stock levels, reservations *(after the design spike)*
- Catalog + pricing read APIs (PDP, PLP-feed, price resolution)
- Admin write APIs for catalog/pricing (consumed by Wave 5's UI)

**Capability-parity checklist** *(each maps to a SAP mechanism identified in the analysis)*
- [ ] Adding a new variant axis (e.g. "Sleeve Length") is a **data change**, requiring no schema migration or deploy
- [ ] A product can be cross-listed under multiple category parents with independent ordering
- [ ] "Saree" and "Sneaker" categories expose genuinely different attribute sets
- [ ] One attribute value feeds both the PDP spec table and the search facet — no second source of truth
- [ ] Price resolves correctly across the full dimensional matrix: SKU-vs-style-vs-group × segment × store × currency × qty-break × date window
- [ ] "From ₹X" rolls up correctly across variants
- [ ] MRP strike-through renders; GST computes correctly across the ₹1,000 apparel threshold
- [ ] One media asset serves thumbnail/zoom/hero without duplicate uploads
- [ ] Draft → approval → active lifecycle works, with per-store publish

**Exit criteria** — a merchandiser can create a style with size×colour SKUs, attributes, imagery, prices in two currencies across two stores, publish it to one store only, and the read API returns exactly the right shape for a PDP.

**Risks**
- **Inventory scope creep.** Run the design spike *first* and time-box it. ATP, backorder, and store-level stock can each be deferred; deciding that explicitly beats discovering it mid-sprint.
- EAV query performance — index and load-test early with realistic catalog volume (10k+ styles, 50k+ SKUs), not at the end.

---

### Wave 2 — Cart → Checkout → Order → Payment *(the revenue spine)*

*Largest and riskiest wave. This is the money path.*

**Scope**
- Cart + entries; the calculation pipeline as ordered `CartPricingStep` beans (price → [promotion hook, empty until W3] → delivery → tax)
- Delivery modes and threshold-ladder delivery costs
- Checkout as independently callable idempotent steps
- Guest checkout with secure lookup token; guest→registered conversion
- Order placement: cart→order conversion with full immutable snapshotting
- `fulfilment_process` persisted state machine + `process_event_inbox`
- Consignments and consignment entries
- Payment: transaction/entry append-only ledger, PSP adapter behind a gateway-agnostic interface, webhook landing + dedup
- Kafka topic design and the transactional outbox relay **(net-new design — see risks)**
- Customer identity, address book, consents, `verification_token` / OTP flows

**Capability-parity checklist**
- [ ] Cart recalculates server-authoritatively on every mutation; client totals are never trusted
- [ ] Checkout steps can be called in any order and repeatedly, without corrupting state (this is what enables guest checkout, resume, and one-page checkout)
- [ ] Guest can complete an order and later retrieve it by token, then convert to a registered account keeping order history
- [ ] Order is a true immutable snapshot: deleting a product does not alter any historical order line
- [ ] Fulfilment saga survives an application restart mid-flow and resumes from its checkpoint
- [ ] A payment webhook arriving twice produces exactly one state transition
- [ ] Payment ledger is append-only — status is derived, never overwritten
- [ ] Order status history is complete and attributable (system vs. user vs. agent)

**Exit criteria** — end-to-end: browse → add to cart → guest checkout → real PSP sandbox payment → order placed → saga advances through webhook events → shipment → delivered. Plus: kill the app mid-saga and prove it resumes.

**Risks**
- 🔴 **Kafka event model is entirely net-new.** The source system has *no message broker at all* — this was the headline finding of the analysis. There is no reference implementation to lean on. Budget a dedicated design spike for topic taxonomy, partitioning keys, ordering guarantees, and idempotency, and treat the topic list in the discovery doc as a starting hypothesis, not a specification.
- 🟠 **PSP behaviour drives saga shape.** If the chosen PSP collapses auth+capture (typical for UPI), several saga states disappear. Confirm Q3 before building the state machine, not after.
- 🟠 Saga durability (Q9) — revisit after the first flows work end-to-end; if the persisted state machine is straining, that's the signal to consider Temporal, and it's much cheaper to learn this at mid-wave than at launch.

---

### Wave 3 — Promotions · Coupons

*Deliberately after Wave 2: promotions plug into an existing cart calculation pipeline. Building them first means building against a hole.*

**Scope**
- **Rule interpreter** — walks the JSONB condition tree against a cart fact object; evaluator + executor strategy registries keyed by definition code
- Seed the `rule_condition_definition` / `rule_action_definition` catalog
- Promotion CRUD, publish/version, product/category index rebuild on publish
- Promotion evaluation wired into the cart pipeline; results, applied actions, consumed entries
- Coupons: single/multi-code, signed bulk generation, redemption with limit enforcement, apply/release on cart, redemption written at placement and reversed on cancellation
- Campaigns

**Capability-parity checklist** — the full mechanic set found in the source must be expressible **as data**, with no new deploy per mechanic:
- [ ] Fixed price · percentage discount · order-level fixed/percentage
- [ ] BOGO · multi-buy · stepped multi-buy (tiered)
- [ ] Bundle target price · partner/perfect-partner (qualifying group unlocks target group)
- [ ] Threshold: discount · free gift · free shipping / delivery-mode change
- [ ] Trigger/potential messages ("add ₹200 more to get…")
- [ ] Group exclusivity, priority ordering, max-runs-per-order all enforced
- [ ] `promotion_consumed_entry` accurately records which lines, what quantity, at what adjusted unit price
- [ ] Results pin to `promotion_version` — an edited promotion never rewrites the meaning of a past order
- [ ] Coupon activates a promotion via the `qualifying_coupons` condition — coupon is **never** itself a discount
- [ ] Redemption limits (total + per-customer) enforced outside rule evaluation
- [ ] Bulk codes verify by signature without a database lookup
- [ ] Applied codes are normalized rows, never a string collection

**Exit criteria** — a merchandiser builds "Buy 2 kurtas, get 30% off the cheaper one, max once per order, Mumbai store only, first 500 redemptions" through the API with **zero code changes**, and the scenario test suite proves the maths.

**Risks**
- 🔴 **The rule interpreter is the single highest-risk custom component in the entire build.** It replaces Drools — a mature engine — with bespoke code. Mitigations: build it first in the wave, behind a clean interface; write the scenario suite (§6) *before* the implementation; keep the interpreter free of any commerce-domain knowledge so it stays unit-testable in isolation.
- 🟠 Promotion stacking is where correctness bugs hide and where money leaks. The consumed-entry model is the defence — do not shortcut it.

---

### Wave 4 — Search · CMS · Storefront *(parallel to W2/W3)*

**Scope**
- Search index mapping generated from `attribute_definition` flags; indexing pipeline (full / incremental / near-real-time via outbox)
- Facets incl. category-scoped dynamic facets; synonyms, redirects, boost/bury/pin
- CMS: pages, templates, slots, components, restrictions, navigation, draft→publish
- Headless CMS delivery API (page→slots→typed components)
- Angular storefront: home, PLP, PDP, cart, checkout, account, order tracking
- Responsive/PWA baseline, performance budget

**Capability-parity checklist**
- [ ] Facet sets differ correctly by category (sleeve length on tops, not on footwear)
- [ ] Product changes reach the index within the agreed freshness SLA
- [ ] Marketing can add a new content block type without a backend deploy *(if flex components chosen — Q16b)*
- [ ] Page content targets audience segments and time windows
- [ ] Preview shows staged content as a chosen segment/date
- [ ] Storefront renders entirely from APIs — no server-side coupling to the backend

**Exit criteria** — full shoppable storefront against real catalog data, PDP/PLP performance within budget, content editable without deploys.

**Risks** — search relevance tuning is genuinely open-ended; time-box it and treat merchandising rules (boost/bury) as the pressure valve. Storefront work is often underestimated: it is a full product build, not a thin veneer.

---

### Wave 5 — Admin · Customer Service · i18n · Returns

**Scope**
- Angular admin app covering the capability list extracted from the Backoffice analysis: catalog/product/variant/media/pricing, CMS authoring, search config + merchandising, promotion rule builder, coupon management, order management, customer support, translation, store config
- Returns: request → approval → pickup → QC → refund, wired to payment refunds
- Support tickets
- Assisted service / agent impersonation with audit *(if Q17 = yes)*
- i18n: DB-backed label store, admin editing, cache invalidation; Hindi + English + priority regional languages

**Capability-parity checklist**
- [ ] A merchandiser can run the full catalog + promotion lifecycle without engineering help
- [ ] The promotion rule builder is genuinely no-code for the full mechanic set
- [ ] Returns handle partial returns, QC failure, and refund reversal of coupon redemptions
- [ ] Every agent action performed on behalf of a customer is attributable to the real agent
- [ ] UI copy is editable per store/locale without a deploy

**Exit criteria** — operations can run a full day of trade (list products, run a sale, process orders, handle returns and support) without developer involvement.

**Risks** — admin scope balloons; prioritise ruthlessly by daily-use frequency. The rule builder UI specifically is far harder than it looks and should start early in the wave.

---

### Wave 6 — Hardening & launch

Load testing (flash-sale spike is the realistic worst case for Indian fashion — plan for it explicitly, including cache stampede protection), security review and pen test, DPDP Act compliance review, data-residency verification, runbooks, on-call, DR drill, soft launch on one store, then progressive rollout.

---

## 5. Cross-cutting workstreams

Run continuously, not as waves:

| Workstream | Notes |
|---|---|
| **Seed & reference data** | Locales/currencies/stores (W0), tax classes + attribute templates (W1), rule definition catalog (W3), CMS templates (W4). Author as versioned, replayable migrations — not manual inserts. |
| **API contracts (Phase 8)** | OpenAPI-first per context, published as each wave lands. Contract tests prevent frontend/backend drift. DTOs never expose JPA entities — enforce this in review. |
| **Observability** | Traces across saga steps, promotion evaluation timing, price resolution timing, index lag. Build in as you go; retrofitting is painful. |
| **Performance budget** | PDP/PLP latency, cart recalc time (promotion evaluation is the risk), index freshness. Track from Wave 1. |
| **Security** | Threat model at Wave 2 (payment + PII), then continuous. PCI scope minimised by tokenization — keep it that way. |

---

## 6. Test strategy *(Phase 10)*

Applied per wave, not deferred. The brief specifically demands comprehensive promotion/voucher scenario tests — that requirement shapes the whole pyramid.

| Layer | Tooling | Coverage target | Applies to |
|---|---|---|---|
| **Unit** | JUnit 5, Mockito, AssertJ | Domain logic, price resolution, rule interpreter, tax computation, saga transitions | Every wave |
| **Repository** | Testcontainers PostgreSQL, real SQL | Every custom query, EAV lookups, price-matching queries, constraint behaviour | W1+ |
| **Service** | JUnit 5 + Mockito | Orchestration logic with collaborators stubbed | Every wave |
| **Integration** | Spring Boot Test + Testcontainers (PG/Redis/Kafka) | Cross-component flows, outbox→Kafka→consumer, saga resumption | W2+ |
| **API/contract** | MockMvc / RestAssured + OpenAPI validation | Every endpoint: happy path, validation, authz, error shape | W1+ |
| **Scenario** | Cucumber or plain JUnit fixtures | **Promotions & coupons — mandatory and exhaustive** (see below) | W3 |
| **Regression** | Golden-file assertions | Pricing and promotion outcomes over a fixed cart corpus; any change in output must be deliberate | W1+ |
| **E2E** | Playwright/Cypress | Critical journeys only: browse→buy, guest checkout, returns | W4+ |
| **Performance** | Gatling/k6 | Flash-sale spike, catalog browse under load, cart recalc under concurrency | W6 (design from W1) |

**Promotion & coupon scenario suite** — write these *before* the interpreter, as the specification:
- Each mechanic in isolation, with boundary quantities (qualify−1, exactly qualify, qualify+1)
- Stacking: multiple promotions on one cart, priority ordering, group exclusivity, max-runs
- Consumed-entry correctness — the same unit must never be consumed twice
- Coupon: valid, expired, not-yet-active, over total limit, over per-customer limit, wrong store
- Coupon + promotion interaction; coupon-awarded-by-promotion
- Cart mutation after promotion applied (add/remove/change quantity → correct re-evaluation)
- Order cancellation reverses redemption; partial return recalculates proportional refund
- Version pinning: edit a live promotion, confirm historical orders are unchanged

**Definition of done, per story:** unit + repository + API tests green, OpenAPI updated, observability in place, capability-parity item ticked, no new critical findings.

---

## 7. Team shape

Reference team assumed by the sizing in §3. Scale down and the parallel tracks serialize; scale up beyond this and coordination cost starts to dominate.

| Squad | Size | Owns |
|---|---|---|
| **Platform** | 2–3 (1 DevOps) | W0 foundations, CI/CD, observability, K8s, cross-cutting infra. Post-W0, becomes enabling/support. |
| **Commerce Core** | 4–5 backend | W1 catalog/pricing/inventory → W2 cart/checkout/order/payment → W3 promotions. **Owns the critical path throughout.** |
| **Experience** | 3–4 (2 backend, 2 Angular) | W4 search, CMS, storefront |
| **Admin & Ops** | 3 (1 backend, 2 Angular) | W5 admin app, CS tooling, i18n. Ramps up during W4. |
| **QA/SDET** | 1–2 | Test harness, scenario suite, automation, performance. Embedded, not a separate gate. |
| **Architect/TL** | 1 | Cross-context consistency, decision gates, review |

**Staffing shape over time:** Platform-heavy at the start, Commerce Core is the constant, Experience joins after Wave 1 opens the catalog APIs, Admin & Ops ramps last.

---

## 8. Risk register

| # | Risk | Sev | Mitigation |
|---|---|---|---|
| R1 | **Rule interpreter proves inadequate** (performance or expressiveness) vs. Drools it replaces | 🔴 High | Build first in W3 behind a clean interface; scenario suite as spec; keep it domain-agnostic. Fallback: a lightweight embedded rules library — the interface makes swapping possible. |
| R2 | **Kafka event model designed from scratch** with no reference implementation | 🔴 High | Dedicated spike in W2; start with a minimal topic set and expand; idempotent consumers everywhere from day one |
| R3 | **Inventory under-specified** — never deep-dived in analysis | 🟠 Med | Time-boxed design spike before W1 build; explicitly defer ATP/backorder if needed |
| R4 | **Returns under-specified** — never deep-dived, high-volume in this vertical | 🟠 Med | Design pass during W2 (it interacts with order status); build in W5 |
| R5 | PSP integration surprises (RBI tokenization rules, settlement, refund semantics) | 🟠 Med | Confirm Q3 early; build against sandbox in W2; keep the adapter interface gateway-agnostic |
| R6 | EAV query performance at catalog scale | 🟠 Med | Load-test with realistic volume in W1, not at the end; index deliberately |
| R7 | Admin app scope balloon | 🟠 Med | Prioritise by daily-use frequency; rule builder starts early |
| R8 | Flash-sale traffic spike overwhelms cart/pricing | 🟠 Med | Redis caching + stampede protection designed in W1; load test in W6 |
| R9 | Parallel tracks drift apart on API contracts | 🟡 Low | OpenAPI-first + contract tests; architect owns cross-context review |
| R10 | Multi-brand assumptions leak (store scoping missed on a query) | 🟡 Low | `StoreContext` enforced in W0; add a test that asserts store isolation per context |

---

## 9. What "launchable v1" means

Minimum coherent scope — anything below this line doesn't trade:

**Must have:** catalog with size/colour SKUs · multi-currency multi-store pricing with GST · inventory with reservations · cart + guest and registered checkout · one PSP live · order placement through delivery · returns · promotions with the core mechanic set · coupons · search with facets · CMS-driven storefront · admin sufficient to run daily trade · Hindi + English.

**Explicitly deferred to post-launch:** B2B/wholesale (schema reserved) · marketplace/multi-seller · subscriptions · advanced search merchandising · AI-assisted translation workflow · assisted service *(unless Q17 says otherwise)* · multi-warehouse split shipment *(unless Q10 says otherwise)*.

---

## 10. Immediate next actions

1. **Answer the Wave-0/1 gates:** inventory depth, and commission the inventory + returns design spikes.
2. **Stand up Wave 0** — module structure, Flyway V1 from the delivered DDL, `StoreContext`, Testcontainers harness, CI/CD.
3. **Choose the PSP (Q3)** — it has the longest procurement/compliance lead time of any open decision, so start it now even though it isn't needed until Wave 2.
4. **Write the promotion scenario suite** — it can be authored during Waves 1–2, well before the interpreter exists, and doing so turns Wave 3's biggest risk into a specification.
5. **Produce Phase 8 API contracts for Wave 1** (catalog/pricing) so the Experience squad can start against mocks the moment Wave 1 opens.
