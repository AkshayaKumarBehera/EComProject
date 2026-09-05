# SAP Commerce → Fashion-Commerce Platform
## Phase 1 & 2 Discovery: Repository Inventory, Domain Map & Architecture Mapping

**Source repo:** `CXCOMCL2211/hybris` — SAP Commerce Cloud 2211.
**Scope:** `bin/platform/ext` + `bin/modules` only. **`bin/custom` is excluded from this analysis by direction** — everything below describes SAP's out-of-the-box platform and module suite, which is the architectural reference being mined for the target platform.
**Target:** a new Spring Boot / Angular multi-store Indian fashion-commerce platform. The goal is to preserve proven commerce *mechanisms* (rule engine, catalog versioning, pricing, checkout saga, CMS, search) while replacing SAP-specific infrastructure (Jalo, FlexibleSearch, ItemType persistence, Drools/KIE, Backoffice, Impex-driven runtime behavior).

---

## 0. How this was produced, and what it does / doesn't cover

Six research passes ran against the repository: five deep domain dives (each reading actual Java/XML/impex — including `javap` decompilation where SAP ships compiled-only jars with no source) and one mechanical structural sweep of every extension's `extensioninfo.xml`/`items.xml`/`spring.xml` to guarantee complete coverage. The rule-engine/promotion/voucher dive spawned five sub-investigations of its own, reflecting that subsystem's weight in the master brief.

This document covers, in the master brief's lettering:
- **A. Repository inventory** — done, §1
- **B. Domain map** — done, §2 (candidate bounded contexts; not yet the final Phase 3 service-boundary design)
- **C. Dependency graph** — done, §3
- **D. SAP Commerce → Target mapping** — done, §4 (consolidated) + §5 (per-domain detail)
- **F/G/H. Rule engine / promotion / voucher architecture** — done in depth, §5.1

**Not yet done** (deliberately — see §7): **E. Database ERD**, the full **Phase 3** bounded-context decision, **I. Migration roadmap**, **J. Implementation plan**. These depend on the classification calls and open questions this document surfaces; per the master brief's own rule 11, this is the review checkpoint before those are built.

### The single most important cross-cutting finding

**There is no async message broker anywhere in the SAP platform/module tree.** No JMS, no Kafka, no AMQP. Everything that *looks* asynchronous — payment status reconciliation, warehouse handoff, order-fulfilment "wait" steps — is actually cron-job polling, hot-folder file-drop import (`cloudhotfolder`/`azurecloudhotfolder`), or the hybris Process Engine's in-process, non-durable `<wait><event>` construct. The target platform's Kafka event model must be **designed from scratch**; this codebase only tells you *where* events are needed (§5.3, §5.4), not how to shape them.

### Other findings worth flagging immediately

- **A full multi-vendor `marketplace` module exists** (`bin/modules/marketplace`, 10 extensions: `marketplaceservices`, `marketplacefacades`, `marketplaceocc`, `marketplacestore`, plus addons) — multi-seller listing and consignment-based fulfilment built on `consignmenttrackingservices` and the rule engine. Directly relevant if the fashion platform is, or may become, a multi-seller marketplace.
- **The China Accelerator localization suite** (48 extensions) is a complete non-Western-market localization reference: local address formats, local payment service providers (Alipay/WeChat Pay integration shape), tax-invoice compliance, local logistics. The specific vendors don't apply to India, but the *structure* — how SAP layers a market-localization suite (address + PSP + tax + logistics + profile) over the base accelerator — is a useful template for Indian-market concerns (UPI/wallet PSPs, GST invoicing, PIN-code serviceability).
- **An `apparelstore` reference storefront ships in the box** (`bin/modules/b2c-accelerator`) — SAP's own fashion sample store (apparel categories, size/color variant data). Small, but it's a literal fashion-domain precedent inside this very codebase.
- **Two parallel promotion engines coexist** (legacy Jalo-based + modern Drools-based) and **two parallel voucher/coupon mechanisms coexist** (legacy `Voucher`-as-`Discount` + modern `AbstractCoupon`+Drools). In both cases the modern mechanism silently supersedes the legacy one via Spring bean-alias substitution, leaving the legacy types intact in the data model but dead at runtime. Anyone reverse-engineering from `items.xml` alone would miss this and could port the dead path. See §5.1.
- **Several shipped modules are not activated**: the newer `search-services` (CIS) search abstraction exists on disk but is absent from `config/localextensions.xml` — the running search stack is classic `solrfacetsearch` + `adaptivesearch`. Migration analysis should follow what's activated, not what's present.

---

## 1. Repository Inventory (Phase 1 / A)

**407 extensions in scope** — 21 in `bin/platform/ext` (platform core) and 386 across 68 thematic subdirectories of `bin/modules` (the SAP module suite). 62 ship a Backoffice cockpit module; 70 are storefront `acceleratoraddon`s; ~49 expose a webroot.

The registry breaks into **39 thematic groups**. Full per-extension tables (name, depends-on, item-type count, Spring bean count, web/addon/backoffice flags, Java file count) are in the companion file `phase1-full-extension-registry.md`; group-level summary:

| # | Thematic group | Ext. | Notes |
|---|---|---|---|
| 1 | Core Platform (`bin/platform/ext`) | 21 | `core` (94 itemtypes, 615 beans), `catalog` (65 itemtypes), `europe1` (pricing), `platformservices` (360 beans), `workflow`, `impex`, `validation`, `processing` — the type system and persistence layer everything builds on |
| 2 | Core Platform Modules (Cloud/Patches/SSO) | 21 | Azure cloud plumbing, patch mechanism, SAML SSO, `deltadetection`, embedded Tomcat |
| 3 | Core Accelerator & Storefront Framework | 16 | The `acceleratorservices`→`acceleratorfacades`→`acceleratorocc` reference-storefront chain; `yacceleratorfulfilmentprocess` (the OOTB order-fulfilment saga, §5.3) |
| 4 | Base Commerce (incl. legacy Promotions & Voucher) | 8 | `basecommerce`, `promotions` (40 itemtypes), `voucher` (16 itemtypes) — the legacy pre-Drools engines, §5.1 |
| 5 | Commerce Services & OCC Web Services | 11 | `commerceservices` (49 itemtypes, 323 beans, 889 Java files) and `commercefacades` (402 beans) — the center of gravity of the whole codebase |
| 6 | Web Services Commons | 5 | Shared REST plumbing (`webservicescommons`, `swaggerintegration`) |
| 7 | Rule Engine & Promotion Engine | 9 | `ruleengine`, `ruleengineservices`, `droolsruleengineservices`, `ruledefinitions`, `promotionengineservices` — §5.1 |
| 8 | Timed-Access Promotion Engine | 7 | "Flash Buy" flash-sale mechanism — §5.1 |
| 9 | Coupons (General & Customer) | 12 | `couponservices`, `couponfacades`, `customercoupon*` — §5.1 |
| 10 | B2B Commerce & Accelerator | 19 | `b2bcommerce`, `b2bapprovalprocess` (order-approval workflow), `b2bacceleratorfacades` — §5.3 |
| 11 | B2B Punchout | 5 | cXML procurement punchout — DROP (no fashion counterpart) |
| 12 | Order Management & Warehousing | 11 | `warehousing` (30 itemtypes, 149 beans), order-management facades/OCC |
| 13 | Consignment Tracking | 8 | Shipment tracking facades/OCC |
| 14 | Selective Cart & Stock Notification | 7 | "Save for later" + back-in-stock alerts — directly relevant to fashion UX |
| 15 | Open Payment Framework (OPF) | 2 | `opfservices`/`opffacades` — SAP's modern gateway-agnostic payment abstraction, §5.4 |
| 16 | Integration APIs (Inbound/Outbound/OData/Webhooks) | 12 | `integrationservices`, `webhookservices`, `outboundsync` — §5.4 |
| 17 | Data Hub Adapter | 4 | Legacy bulk master-data import pipeline — likely DROP (modern ETL/Flyway seeding supersedes) |
| 18 | Event Tracking, Message Center, API Registry & BTP/Kyma | 13 | Cross-cutting integration infra |
| 19 | Assisted Services | 12 | Agent-on-behalf-of-customer — §5.5 |
| 20 | Customer Service & Ticketing | 7 | `ticketsystem` (21 itemtypes) |
| 21 | Customer Interests, Notifications & Entitlements | 14 | Wishlists-adjacent interests, stock alerts, notification channels |
| 22 | Personalization (Core & yProfile) | 16 | CDS segmentation — plugs into the rule engine, §5.1 |
| 23 | Personalization Search | 5 | Segment-aware search tuning |
| 24 | Personalization Promotions | 5 | The `cx_aware_promotion` rule condition — §5.1 |
| 25 | CDS Merchandising & Profile/Segmentation | 8 | — |
| 26 | CMS / Web Content Management | 8 | `cms2` (47 itemtypes, 306 beans), `cmsfacades` (805 beans), `cmsocc` — §5.5 |
| 27 | SmartEdit | 7 | SAP's own Angular CMS-editing SPA — direct precedent for the new admin app |
| 28 | Search: Adaptive Search | 6 | Business-user merchandising layer over Solr |
| 29 | Search: Search Services (CIS) | 5 | **Present but not activated** — ignore for migration |
| 30 | Search: Solr / Search & Navigation | 4 | `solrfacetsearch` (40 itemtypes, 199 beans) — the running search stack, §5.5 |
| 31 | Backoffice Framework & Applications | 10 | The Cockpit framework (`backoffice`, `platformbackoffice`, `pcmbackoffice`) — REPLACE wholesale |
| 32 | Subscriptions | 9 | Recurring/subscription commerce (`subscriptionservices`, 25 itemtypes) — potentially relevant for a fashion subscription-box model |
| 33 | Configurator / Complex Products (SAP CPQ) | 11 | Variant-configuration/CPQ — not relevant to fashion, DROP |
| 34 | Configurable Bundles & Text-Field Configurator | 14 | Fixed/templated bundle selling — the *bundle* concept (not CPQ) could serve fashion "outfit sets" |
| 35 | Marketplace | 10 | Multi-vendor marketplace layer — **flagged in §0** |
| 36 | China Accelerator (Localization Suite) | 48 | Market-localization template — **flagged in §0** |
| 37 | B2C Accelerator & Addons | 7 | **`apparelstore`** fashion reference store, `wishlist`/`wishlistfacades`, `captchaaddon` |
| 38 | yforms (Orbeon Dynamic Forms) | 7 | Dynamic form builder — low priority |
| 39 | Cloud Hotfolder & Misc Infra | 4 | Azure hot-folder file-drop import plumbing |

---

## 2. Domain Map (Phase 1→3 bridge / B)

Business-capability groupings mapped against the master brief's 25 target contexts. This is the input to Phase 3, not its output — final service boundaries need the §6 decisions first.

| Target context | What the SAP codebase provides | Deep-dive |
|---|---|---|
| Identity & Customer | `User`→`Customer`, address book, guest→registered conversion, consent (`ConsentTemplate`/`Consent`) | §5.3 |
| Organization / B2B | `OrgUnit`/`B2BUnit` materialized-path tree, `B2BUserGroup`, `b2bapprovalprocess` workflow | §5.3 (deprecated for B2C launch) |
| Store | `BaseSite`→`BaseStore` request-scoped context, per-store process selection | §5.3 |
| Catalog | `Catalog`/`CatalogVersion`, generic sync/versioning mechanism | §5.2 |
| Product | `Product` + classification EAV | §5.2 |
| Category | `Category` DAG; classification-as-category-tree | §5.2 |
| Media | `Media`/`MediaContainer`, ordered galleries, `mediaconversion` | §5.2 |
| Inventory | Stock service touched via facades/`warehousing`; **not deep-dived — needs a Phase-3 pass** | — |
| Pricing | Europe1 `PriceRow` dimensional model | §5.2 |
| Tax | `TaxRow` (same `PDTRow` shape) | §5.2 |
| Promotion | Two coexisting engines; the data-driven one is live | §5.1 |
| Voucher | Coupon subsystem shadowing legacy voucher | §5.1 |
| Cart | `CommerceCartCalculationStrategy` pipeline | §5.3 |
| Checkout | `CheckoutFacade` step-based contract | §5.3 |
| Order | `AbstractOrder` + BusinessProcess state machine | §5.3 |
| Payment | `payment` module transaction model + OPF abstraction | §5.4 |
| Shipping | `Consignment` sub-saga, warehousing split strategies | §5.3, §5.4 |
| Returns | `return-process.xml` in OOTB fulfilment + `warehousing` return flows — **not deep-dived; flagged** given India's high fashion-return rates | §5.3 |
| Customer Service | `ticketsystem` + assisted-service impersonation | §5.5 |
| Search | Solr indexed-type/property/facet model + adaptive-search merchandising | §5.5 |
| CMS/Content | Page→slot→component, proven headless via `cmsocc` | §5.5 |
| Notifications | `notificationservices` channel abstraction (structural pass only) | — |
| Analytics | `eventtracking*`, `hybrisanalyticsaddon` (structural pass only) | — |
| Rule Engine | Definition metadata → serialized rule tree → IR → DRL → KIE | §5.1 |
| Integration | Integration-APIs stack, webhooks, hot-folder | §5.4 |

**Candidate contexts the codebase suggests beyond the brief's list**: **Marketplace/Multi-Seller** (if in scope), **Subscriptions** (fashion box/membership models), **Assisted Service** as its own context rather than folded into Customer Service.

---

## 3. Dependency Graph (Phase 1 / C)

Simplified spine — the layering that everything else hangs off:

```mermaid
flowchart TB
    core["core (94 itemtypes, 615 beans)"] --> catalog
    core --> platformservices
    catalog --> europe1
    catalog --> commerceservices
    europe1 --> commerceservices
    basecommerce --> commerceservices
    promotions -->|legacy engine| basecommerce
    voucher -->|legacy engine| basecommerce
    ruleengine --> ruleengineservices --> droolsruleengineservices
    droolsruleengineservices --> promotionengineservices
    ruledefinitions --> promotionengineservices
    promotions -->|shared result model| promotionengineservices
    couponservices --> promotionengineservices
    commerceservices --> commercefacades
    commerceservices --> b2bcommerce --> b2bapprovalprocess
    cms2 --> acceleratorcms
    commercefacades --> acceleratorfacades
    acceleratorcms --> acceleratorfacades
    acceleratorfacades --> acceleratorocc
    commercefacades --> commercewebservices
    acceleratorfacades --> b2bacceleratorfacades
    solrfacetsearch --> commerceservices
    adaptivesearch --> solrfacetsearch
    cms2 --> cmsfacades --> cmsocc
    cmsfacades --> cmswebservices
    acceleratorservices --> yacceleratorfulfilmentprocess
    warehousing --> warehousingfacades
```

**Practical implication**: `commerceservices` + `commercefacades` are the true center of gravity — nearly every business module depends on them. In a strangler/incremental approach they are the load-bearing walls; in a greenfield rebuild (the actual plan) they are the best single reference for "what a commerce service layer must cover."

---

## 4. Consolidated SAP Commerce → Target Mapping (Phase 2 / D)

Verdict distribution across the ~100 OOTB components classified in §5:

- **KEEP-as-pattern** (~40): mechanism is sound and vertical-agnostic — reimplement the *idea* in Spring Boot idiom, never port the code.
- **TRANSFORM** (~18): right mechanism, implementation must change substantially (XML process engine → durable state machine + Kafka; Solr config items → Elasticsearch mappings).
- **REPLACE** (~10): swap for an equivalent modern library or a purpose-built Angular admin (Backoffice, Drools runtime, EhCache-era caching).
- **DEPRECATE** (~8): valuable but out of scope for a B2C-first launch (B2B org/approval, quote/RFQ, punchout) — reserve schema room, don't build.
- **DROP** (~25): SAP-platform-internal or irrelevant vertical machinery (Jalo layer, Data Hub, CPQ configurator, inactive `search-services`).

Three cross-domain KEEP-as-pattern themes to internalize before the detail:

1. **One generic versioning mechanism scopes everything catalog-aware** — a declared natural key + version FK + sync-status contract, reused identically by products, prices, categories, and CMS content. Build once in the target as a shared `Publishable`/`VersionedEntity` abstraction.
2. **Everything asynchronous is "wait for a named external event"** — fulfilment, warehouse handoff, payment callbacks, human approval. Preserve the concept; fully replace the in-process engine with Kafka + a durable state machine.
3. **Everything variant/attribute-driven is metadata (EAV), not schema-per-type** — classification attributes and schema-less variant axes align exactly with fashion needs (fabric/fit/season/size/color) and should feed search facets from the same source of truth.

---

## 5. Domain Deep-Dives

### 5.1 Rule Engine, Promotion & Voucher/Coupon Architecture (Phase 5–7 / F, G, H)

The deepest-treated area, per the master brief. Note an evidence caveat: `ruleengine`, `ruleengineservices`, `droolsruleengineservices`, `ruledefinitions`, and the promotion/coupon service extensions ship **compiled-only** (no `src/`, just `bin/*server.jar`); class structure was recovered via `javap` decompilation plus the always-textual `items.xml`/`spring.xml`/`*.impex`. The object model and pipeline below are solid; exact method-body algorithmics are inferred from signatures and wiring.

#### 5.1.1 Three representations of a rule — none of them is the DRL

1. **Definition metadata** (persistent): `RuleConditionDefinition`/`RuleActionDefinition` + `*Parameter`/`*Category`/`*RuleTypeMapping` children — the catalog of *available building blocks* for the rule-builder UI. Each carries an `id`, a `translatorId` (Spring bean name), and typed, validated parameter specs. Seeded via impex (`essentialdata-definitions*.impex` in `ruledefinitions` and `promotionengineservices`).
2. **Authored instance data** (non-persistent DTO serialized into CLOBs): `RuleConditionData`/`RuleActionData` trees referencing `definitionId` + parameter values, stored inside `SourceRule.conditions`/`SourceRule.actions`. **There is no normalized join table for a rule's conditions — reconstructing rule logic requires deserializing CLOB content.** A genuine migration hazard for anyone assuming `items.xml` describes the system.
3. **Compiler IR** (transient): `RuleIr*` condition/action trees produced by per-definition translator beans, rendered to **DRL text** by `DefaultDroolsRuleTargetCodeGenerator` and persisted as `DroolsRule.ruleContent`.

#### 5.1.2 Compile → deploy → evaluate pipeline

1. A business user composes a `SourceRule` (or promotion-flavored `PromotionSourceRule`) in the Backoffice rule builder.
2. `RuleMaintenanceService.compileAndPublishRules(...)` (interactive or via `RuleEngineCompilePublishJobPerformable` cron) drives translation → IR → DRL.
3. `DefaultRuleEngineKieModuleSwapper` writes the module's rules into a Drools `KieFileSystem`, identifies the compiled module by **Maven coordinates** (`DroolsKIEModule.mvnGroupId/ArtifactId/Version`), builds via `KieBuilder` — full or **incremental** when few rules changed — and atomically swaps the active `KieContainer`. Optionally persists compiled bytecode as a `DroolsKIEModuleMedia` blob so other cluster nodes restore instead of recompiling (Centralized Module Compilation).
4. At evaluation (every cart recalculation), `DefaultCommerceRuleEngineService` assembles **RAO facts** (`CartRAO`/`OrderEntryRAO`/`UserRAO`/`CouponRAO`/…) via pluggable `RAOProvider`s and evaluates them in a **pooled** `KieSession` (sessions recycled per container version, not created fresh).
5. Fired rules' RHS invokes a generic dispatcher keyed by `actionId` → `DefaultRuleExecutableAction` → a `*RAOAction` bean that mutates working-memory facts (`DiscountRAO`, `OrderEntryConsumedRAO`) — a double indirection that keeps DRL text stable when Java implementations change.
6. `DefaultPromotionActionService`/`DefaultPromotionRuleActionService` translate result facts into persisted `PromotionResult`/`AbstractRuleBasedPromotionAction`/`PromotionOrderEntryConsumed` rows and apply monetary effects as classic `DiscountValue`s so the standard totals pipeline picks them up.
7. `RuleGroup.exclusive` and `AbstractRule.maxAllowedRuns` are enforced by **agenda filters at evaluation time** (`RuleAndRuleGroupTrackingAgendaFilter`); group/priority/max-run semantics are baked into compiled rule metadata (`RULEMETADATA_RULEGROUP_CODE`, `_RULEGROUP_EXCLUSIVE`, `_MAXIMUM_RULE_EXECUTIONS`) plus a dynamic `CartBasedMaxRuleExecutionsFunction` — not a post-hoc orchestration service.
8. Versioning hygiene: a checksum interceptor prevents republishing unchanged rules from bumping versions; historical DRL content is archived for audit/rollback; `RuleStatus` transitions UNPUBLISHED → PUBLISHED → MODIFIED.

#### 5.1.3 Two parallel promotion engines

- **Legacy** (`base-commerce/promotions`): hard-coded concrete types, one Java class per mechanic — `ProductFixedPricePromotion`, `ProductPercentageDiscountPromotion`, `ProductBOGOFPromotion`, `ProductMultiBuyPromotion`, `ProductSteppedMultiBuyPromotion` (tiered), `ProductBundlePromotion`, `ProductPerfectPartnerPromotion` (+1:1 and bundle variants), `OrderThresholdDiscountPromotion` (+free-gift / free-voucher / change-delivery-mode variants). Restrictions (`PromotionProductRestriction`/`PromotionUserRestriction`/`PromotionOrderRestriction`) run as a **post-match Java filter** (`AbstractPromotionRestriction.evaluate(...)`).
- **Modern** (`promotion-engine/promotionengineservices`): one generic `RuleBasedPromotion` itemtype; the mechanic is **data** — which `RuleActionDefinition`(s) the author picks: `y_order_percentage_discount`, `y_order_fixed_discount`, `y_order_entry_{percentage,fixed}_discount`, `y_order_entry_fixed_price`, `y_target_bundle_price`, `y_free_gift`, `y_partner_order_entry_*` (perfect-partner), `y_subset_order_entry_*` (multi-buy with a `distribute_strategy`), `y_change_delivery_mode`, `y_trigger_message*`. Conditions (`y_cart_total`, `y_qualifying_products`, `y_qualifying_categories`, `y_target_customers`, `y_product_price`, `y_order_threshold_perfect_partner`, `y_qualifying_group_types`, plus structural `y_group`/`y_container`) are **compiled Drools LHS pattern matching** — no separate restriction filter at runtime.
- Both implement the same `PromotionsService` interface and share one persisted result model (`PromotionResult` / `AbstractPromotionAction` / **`PromotionOrderEntryConsumed`** — the authoritative link from a fired promotion back to the exact order entries, quantities, and adjusted unit prices it consumed). A `LegacyModeChecker` bean switches the `promotionsService` alias on `promotions.legacy.mode`; the rule-based engine is what's live in a modern install.
- **The mechanic catalog is not enumerable from `items.xml`** — it lives in the impex-seeded definition rows plus their translator/RAOAction Java pairing. Migration tooling must parse the essential-data impex too.

#### 5.1.4 Voucher vs. coupon — one silently shadows the other

The legacy `voucher` extension models `Voucher extends Discount` — a self-contained discount evaluated through its own Java `Restriction` hierarchy (`ProductRestriction`, `ProductQuantityRestriction`, `ProductCategoryRestriction`, `OrderRestriction`, `DateRestriction`, `UserRestriction`, `NewCustomerRestriction`, `RegularCustomerOrderQuantityRestriction`, `RegularCustomerOrderTotalRestriction`), with `SerialVoucher` (generated codes) and `PromotionVoucher` (single code + redemption caps) subtypes and `VoucherInvalidation` as the redemption audit record. No Drools involvement.

The modern `couponservices` models `AbstractCoupon` → `SingleCodeCoupon`/`MultiCodeCoupon` as **pure identity/eligibility objects — deliberately not discounts**. A coupon produces a discount only by being referenced in a Drools condition: applying a code stores it in `AbstractOrder.appliedCouponCodes`; `CouponRaoPopulator` turns each valid code into a `CouponRAO` fact; the `y_qualifying_coupons` condition compiles to `CouponRAO.couponId IN [...]` in the rule's LHS. The mirror `y_given_coupon` action lets a promotion *award* a coupon (materialized post-checkout by a place-order hook generating a real `MultiCodeCoupon` code). `MultiCodeCoupon` codes are bulk-generated cryptographically (alphabet + signature, verifiable without a DB hit); `CodeGenerationConfiguration` templates the code shape. Redemption limits (`maxTotalRedemptions`/`maxRedemptionsPerCustomer`) are enforced **outside Drools** by strategy beans querying `CouponRedemptionDao`; `CouponRedemption` rows are written only on order placement and deleted on order cancellation; a cart-validation hook silently releases codes that became invalid.

**Critically: `couponservices` overrides `voucher` by Spring bean-alias substitution** — `CouponVoucherService` is aliased to `voucherService`, `DefaultCouponFacade` to `voucherFacade`, coupon hooks into the generic voucher hook slots. The legacy `Voucher`/`Restriction` types remain in the data model but are **architecturally dead** at runtime. Treat coupon + rule engine as the actual mechanism; the voucher extension is a compatibility shim.

A separate `customer-coupon` module (`customercouponservices` etc.) layers customer-specific coupon assignment on top via `CustomerCouponForPromotionSourceRule` — relevant follow-up if customer-targeted/loyalty coupons matter.

#### 5.1.5 Adjacent engines: Flash Buy & Personalization-Promotions

- **Timed-Access ("Flash Buy")**: a `FlashBuyCoupon` (a `SingleCodeCoupon` subtype) binds a flash-sale window to an ordinary `PromotionSourceRule` plus a per-order quantity cap, enforced procedurally via cart-validation and place-order hooks, with paired CronJobs mutating the product's max-order-quantity at window open/close. It does *not* extend the rule-condition palette — it sits alongside the engine. Its OCC companion was never built in this deployment (no compiled jar) — the feature is likely unused here.
- **Personalization-Promotions**: the genuine, sanctioned extension pattern — registers a real `RuleConditionDefinition` (`cx_aware_promotion`, "Personalized") mapped to `PromotionSourceRule`, whose translator compiles a Drools condition checking for a `CxPromotionActionResultRAO` fact injected via an extended `UserRAO` when a CDS segment/variation action fires. This is how segment-targeted promotions work: a merchandiser adds a "Personalized" condition to an ordinary promotion rule. It requires both `personalizationservices` and `promotionengineservices` — migrating the concept means bringing both halves.

#### 5.1.6 Classification: Rule/Promotion/Voucher

| Component | Verdict | Reasoning |
|---|---|---|
| Definition-metadata model (`Rule{Condition,Action}Definition` + parameters/categories/type-mappings) | **KEEP-as-pattern** | A DB-backed, business-configurable "building blocks" catalog is valuable regardless of runtime engine |
| Authored rule tree serialized as CLOB | **TRANSFORM** | Keep the serializable condition/action tree; store as queryable JSONB, not opaque CLOB |
| Compiler IR layer | **DROP** (as a layer) | Exists only to bridge to DRL generation; unnecessary without Drools |
| Drools/KIE compile + Maven-identity modules + session pooling + incremental build | **REPLACE** | Brief mandates no Drools/KIE. Recommendation: a lightweight interpreter walking the JSON condition tree against a fact object — no compile step at all; typical promotion complexity doesn't need Rete. Revisit only if rule counts/complexity demand it |
| RAO fact model | **KEEP-as-pattern, TRANSFORM** | A flattened evaluation-time fact object decoupled from the JPA graph is good practice under any engine |
| Promotion mechanic catalog (fixed price, %, BOGO, multi-buy, stepped, bundle, partner, threshold-*) | **KEEP-as-pattern** | Proven, comprehensive set. Implement as typed action definitions + parameters (modern engine's shape), not class-per-mechanic (legacy shape) |
| Group/priority/max-runs/exclusivity + `PromotionOrderEntryConsumed` consumption tracking | **KEEP-as-pattern** | Necessary stacking controls; consumed-entry tracking is the audit backbone |
| Coupon as identity object referenced by condition (not a discount) | **KEEP-as-pattern** | The cleanest separation in the whole subsystem — carry it forward directly |
| Legacy voucher `Restriction` taxonomy (product/category/order/date/user/new-customer/order-count/lifetime-spend) | **KEEP-as-pattern (restated)** | Exactly the restriction types real voucher rules need; rebuild as composable predicates, drop the class hierarchy |
| Signed bulk code generation + `CodeGenerationConfiguration` | **KEEP-as-pattern** | Verifiable code generation without DB lookups scales for large campaigns |
| Redemption tracking outside the rule engine | **KEEP-as-pattern** | Correct separation of bookkeeping from evaluation |
| Legacy Jalo promotion engine + legacy voucher runtime path | **DROP** | Dead at runtime already; do not port |
| Flash Buy | **DEPRECATE** | Likely unused here; if flash sales are wanted, the "coupon + qty cap + scheduled window" shape is trivial to rebuild natively |
| `cx_aware_promotion` personalization condition | **KEEP-as-pattern (later)** | Valuable for fashion merchandising once a segmentation engine exists in the target |

---

### 5.2 Catalog, Product & Pricing Architecture

#### 5.2.1 Catalog versioning: one generic mechanism

Any itemtype becomes catalog-scoped via three `<custom-properties>` markers: `catalogItemType`, `catalogVersionAttributeQualifier` (which attribute holds the `CatalogVersion` FK), and `uniqueKeyAttributeQualifier` (the cross-version natural key — `code` for `Product`; the full tuple `product,pg,user,ug,unit,minqtd,currency,net` for `PriceRow`). The same pattern scopes categories, keywords, media, prices, and CMS content — it is genuinely generic infrastructure, and the strongest single candidate to reimplement as a shared `Publishable`/natural-key interface rather than per-entity draft/live logic.

Sync (`SyncItemJob`/`CatalogVersionSyncCronJob`) is a batch cron-diff-and-copy engine: match source items to target counterparts by natural key, create/update/delete, track per-item drift in `ItemSyncTimestamp` (`SyncItemStatus`: IN_SYNC / NOT_SYNC / COUNTERPART_MISSING / …) with per-type sync priority ordering (taxes before prices before discounts) and per-attribute sync config. A separate `CompareCatalogVersionsJob` produces non-mutating diff reports. **The batch-cron mechanics are an artifact of hybris's monolithic single-DB design — replace with event-driven publish or an explicit publish transaction; keep the sync-status/audit-trail concept.** This is the single biggest complexity lever in the system (see §6 Q11).

#### 5.2.2 Variants: two mechanisms, pick the schema-less one

- **Typed** (`VariantType`/`VariantAttributeDescriptor`/`VariantProduct`): compile-time variant axes requiring hybris's type-system code generation to add an axis. **DROP.**
- **Schema-less** (`basecommerce`: `GenericVariantProduct` + `VariantCategory`/`VariantValueCategory` with a `sequence`): variant axes as ordered, named value sets — adding "Fabric" as a new axis is a **data change, not a schema migration**. This is exactly the fashion size/color/style model. **KEEP the pattern**, but as a first-class `VariantAxis`/`VariantAxisValue`/`ProductVariant` model rather than overloading the category tree (which hybris itself found confusing).

The facade layer's `ProductVariantMatrixPopulator` assembles a nested-axis matrix (Color → Size → SKU) with representative data copied to parent nodes so "pick color, then size" flows don't load every leaf SKU — worth replicating.

#### 5.2.3 Classification: EAV attribute templates that double as facet source-of-truth

`ClassificationSystem extends Catalog` (classification is itself versioned); `ClassificationClass extends Category` (the attribute-template node); `ClassificationAttribute` (typed: string/number/boolean/enum/date/reference); `ClassAttributeAssignment` (the class↔attribute join carrying the real metadata: mandatory, localized, multiValued, unit, position, visibility); `ClassificationAttributeValue` for enum values; `ProductFeature` rows materialize actual per-product values. **Class = product-type-specific attribute template; assignment = which fields the template exposes; feature = the value.** This is precisely the fabric/fit/season/occasion filterable-attribute system fashion needs, and it feeds Solr facets directly (§5.5). **KEEP the pattern** as a leaner `AttributeDefinition`/`AttributeValue`/`ProductAttributeValue` EAV; **DROP** the industrial classification import formats (eClass/ETIM/ProfiClass enums).

#### 5.2.4 Pricing: dimensionally complete and battle-tested

`PDTRow` (shared abstract base of `PriceRow`/`TaxRow`/`DiscountRow`) keys every row by **product-or-group × user-or-group × unit × quantity-break × currency × date-range × channel**, with pre-resolved match qualifiers for fast lookup. Group membership attaches to `Product` (`Europe1PriceFactory_PPG/PTG/PDG`) and `User`/`UserGroup` as dynamic enums — pricing can target "product group × customer group" without per-SKU rows. `CommercePriceService` layers variant-aware rollup ("from ₹X" walks all variants for the global minimum); volume pricing falls out of multiple rows with different `minqtd` breaks. **KEEP the pattern** as a `PriceBookEntry` shape — it directly supports multi-currency, multi-store, seasonal-sale-window, and future wholesale-tier pricing. India-specific note: the same shape carries GST slab modeling via `TaxRow` + category-scoped tax groups.

#### 5.2.5 Classification: Catalog/Product/Pricing

| Component | Verdict |
|---|---|
| Catalog + CatalogVersion draft→publish model | **KEEP pattern** |
| Generic natural-key catalog-scoping metadata | **KEEP pattern** — express as code (interface/annotation), not string metadata |
| Batch-cron sync engine | **TRANSFORM** → event-driven publish or explicit publish transaction |
| Typed variants (`VariantType`) | **DROP** |
| Schema-less variants (`GenericVariantProduct` + value categories) | **KEEP pattern** as first-class variant-axis model |
| Classification EAV | **KEEP pattern**; drop industrial import formats |
| Europe1 `PriceRow`/`TaxRow`/`DiscountRow` dimensional shape | **KEEP pattern** |
| Price/tax/discount group targeting (dynamic enums) | **KEEP pattern** — as first-class `CustomerSegment`/price-group entities |
| `ProductReference` typed cross-sell links | **KEEP pattern** — "complete the look" / "you may also like" |
| OOTB `wishlist`/`wishlistfacades` | **KEEP as feature, rebuild** — core fashion UX |
| Dual search abstraction (`solrfacetsearch` + inactive `searchservices`) | **REPLACE** with one modern engine (§5.5) |
| Jalo layer, dynamic-attribute-handler naming conventions | **DROP**; keep the computed-field idea as service-computed projections |
| `Company`/`Agreement` B2B catalog assignment | **DEPRECATE** |

---

### 5.3 Customer, Cart, Checkout & Order Architecture

#### 5.3.1 Cart calculation: a swappable strategy pipeline

`DefaultCommerceCartCalculationStrategy.calculateCart(...)`: dirty-check → transaction → `beforeCalculate` hooks → `CalculationService.calculate` (entry prices, discounts, totals, tax) → `PromotionsService.updatePromotions` (site-scoped promotion groups) → delivery-cost re-derivation → `afterCalculate` hooks → optional external-tax call outside the transaction. **KEEP the pattern** — calculation → promotions → delivery → tax, each independently swappable — as an ordered list of Spring `CartPricingStep` beans with `@Transactional` instead of manual transaction management.

#### 5.3.2 Checkout: independently callable idempotent steps

`CheckoutFacade` exposes delivery-address, delivery-mode, and payment selection as individually callable methods; the wizard sequence is a UI convention, not a domain constraint — which is exactly what enables guest checkout, cart resume, express/one-page checkout. `AcceleratorCheckoutFacade`/`CheckoutPciStrategy` layer express-checkout and hosted-page-vs-tokenized-fields (PCI) concerns on top. **KEEP the pattern**, backed by a `CheckoutSession` aggregate.

#### 5.3.3 Order fulfilment: the load-bearing BusinessProcess/Action state machine

The OOTB reference (`yacceleratorfulfilmentprocess`'s `order-process.xml` + `consignment-process.xml`, with `warehousing`/`yacceleratorordermanagement` providing the sourcing-aware variant) is a durable, resumable saga: check order → authorize payment → fraud check (may **wait** for manual review) → take payment → **split order** into per-warehouse `Consignment`s → per-consignment sub-saga (send to warehouse → wait for ack → ship/pickup confirmation) → join → complete. Every `<wait>` node blocks on a **named event** (`${process.code}_EventName`) fired by webhook handlers, warehouse listeners, or human decisions. A parallel `return-process.xml` exists for returns.

**This is the central mechanism to preserve conceptually — order fulfilment as a durable, checkpointed, event-resumed workflow — while fully replacing the engine** (in-process, XML-defined, non-durable) with a persisted state machine driven by Kafka events (see §0: there is no broker to inherit). `OrderStatus`/`ConsignmentStatus`/`PaymentStatus` are **dynamic enums** used as denormalized read-model fields; the process's own state is authoritative. Decide explicitly whether the target keeps that split or goes event-sourced (§6 Q8).

#### 5.3.4 Org/approval: a clean future-B2B template

`Company` (extends `UserGroup` — an org is a group of users) → `OrgUnit` (self-referencing materialized-path tree, in `commerceservices`) → `B2BUnit`/`B2BCustomer` (`b2bcommerce`), with roles as group membership (`B2BUserGroup`) and spend control via `B2BCostCenter`/`B2BBudget`/`B2BBookingLineEntry`. **Approval is its own BusinessProcess** (`b2bapprovalprocess` + the accelerator's order-approval flow): rule-gated auto-approve vs. find-approvers vs. admin fallback, bridging into the generic `workflow` module for the human decision, rejoining fulfilment only after approval. **DEPRECATE for B2C launch**; reserve an `AWAITING_APPROVAL` status slot and a nullable `organization_id` now (cheap) so a wholesale channel later doesn't force a redesign.

#### 5.3.5 Multi-store context threading

`BaseSite`→`BaseStore` carries `defaultCurrency`/`defaultLanguage`/`taxGroup`/`net` and — notably — **`submitOrderProcessCode`**: the fulfilment process variant is selectable *per store*, which is how one codebase runs different order flows per brand/channel. Context is request-scoped (`BaseSiteService.getCurrentBaseSite()`); every OCC endpoint is addressed `/{baseSiteId}/users/{userId}/carts/{cartId}/...` — site as a first-class path segment. **KEEP the pattern** as a request-scoped `StoreContext` resolved from subdomain/header, including the per-store process-variant idea.

#### 5.3.6 Classification: Customer/Cart/Checkout/Order

| Component | Verdict |
|---|---|
| BusinessProcess/Action fulfilment saga | **KEEP pattern, REPLACE engine** (persisted state machine + Kafka) |
| Cart-calculation strategy pipeline | **KEEP pattern, TRANSFORM implementation** |
| Checkout step-based facade contract + PCI strategy | **KEEP pattern** |
| Address book + order-time address snapshot | **KEEP pattern** |
| Guest checkout (`registerGuestForAnonymousCheckout`/`convertGuestToCustomer`, order GUID lookup) | **KEEP pattern** — expected by Indian B2C shoppers |
| Multi-store context (`BaseSite`/`BaseStore`, per-store process selection) | **KEEP pattern, TRANSFORM implementation** |
| OCC REST addressing convention | **KEEP pattern** |
| Populator/converter model↔DTO separation | **KEEP pattern** (as MapStruct mappers) |
| Consent management (`ConsentTemplate`/`Consent`) | **KEEP pattern** — maps to India's DPDP Act needs |
| B2B org tree, spend control, approval workflow | **DEPRECATE** — document, reserve schema room |
| Quote/RFQ subsystem (`Quote`, `QuoteProcess`) | **DEPRECATE** |
| B2B punchout (`b2bpunchout*`) | **DROP** |
| `warehousing` sourcing/ATP engine | **TRANSFORM** — keep sourcing-strategy concepts; needs the dedicated inventory pass (§2) |
| Jalo remnants | **DROP** |

---

### 5.4 Payment, Integration & Fulfilment-Adjacent Infrastructure

#### 5.4.1 Payment: the platform transaction model + OPF

The OOTB `payment` module (with `paymentstandard` and the core `PaymentTransaction`/`PaymentTransactionEntry` types) establishes the durable shape: a transaction per order per gateway, with an **append-only entry ledger** (one row per AUTHORIZATION/CAPTURE/REFUND/VOID operation, each with amount, gateway reference/request id, and a normalized three-value outcome ACCEPT/REVIEW/DECLINE). The **Open Payment Framework** (`opfservices`/`opffacades`) is SAP's modern gateway-agnostic abstraction over this. The China Accelerator's PSP integrations (`chinesepspalipayservices`, `chinesepspwechatpayservices`) demonstrate the redirect/hosted-page + webhook-reconciliation pattern for local-market PSPs — structurally the same integration shape Razorpay/PayU/Cashfree require for India (hosted checkout, server-to-server callback, polling fallback).

**KEEP-as-pattern**: the append-only transaction/entry ledger; the staged auth → fraud-review-wait → capture flow (with the caveat that UPI/wallet rails often collapse auth+capture — §6 Q3); per-{method × operation} strategy beans; hosted-page redirect + return-URL reconciliation; webhook idempotency via a dedup key. **REPLACE**: all vendor-specific code with one modern Indian PSP adapter behind a generic `OutboundAdapter` + `PartnerConfig` resolver shape (per store/country — the multi-merchant credential-resolution need falls straight out of the multi-store requirement).

#### 5.4.2 Integration APIs: the generic in/outbound stack

`integrationservices`/`inboundservices`/`outboundservices`/`odata2services` provide a metadata-driven integration-object model (declare which types/attributes are exposed, get OData CRUD + outbound sync for free), `webhookservices` adds event-driven outbound webhooks, `outboundsync` + `deltadetection` add change-data-capture-style delta publishing. **The concepts map to the target** as: OpenAPI-first REST APIs (replacing OData), a transactional outbox + Kafka for outbound change events (replacing outboundsync/deltadetection polling), and standard webhook publishing. **Data Hub adapter: DROP** (legacy import pipeline; Flyway-seeded reference data + a proper ETL replaces it).

#### 5.4.3 File-based integration

`cloudhotfolder`/`azurecloudhotfolder` implement hot-folder file-drop import (CSV/impex landed in cloud storage, picked up by a Spring Integration pipeline). Fashion retail still meets file-based feeds (brand catalogs, logistics manifests, reconciliation files) — **KEEP the pattern** as a thin S3/Blob-triggered ingestion pipeline; drop the impex coupling.

#### 5.4.4 Classification: Payment/Integration

| Component | Verdict |
|---|---|
| Append-only payment transaction/entry ledger | **KEEP-as-pattern** |
| Staged auth/fraud/capture flow + review-wait | **KEEP-as-pattern** (validate against UPI's collapsed auth+capture) |
| Hosted-page redirect + webhook reconciliation (China PSP shape) | **KEEP-as-pattern** for Indian PSPs |
| OPF gateway abstraction | **KEEP-as-pattern**, reimplemented as a Spring strategy registry |
| Integration-object metadata model / OData stack | **TRANSFORM** → OpenAPI REST + outbox/Kafka |
| `webhookservices` outbound webhooks | **KEEP-as-pattern** |
| `outboundsync` + `deltadetection` | **TRANSFORM** → transactional outbox + CDC |
| Hot-folder ingestion | **KEEP-as-pattern**, cloud-storage-triggered |
| Data Hub adapter | **DROP** |
| B2B punchout | **DROP** |
| Marketplace module (`marketplaceservices` — vendor onboarding, vendor-scoped catalogs/consignments, commission) | **KEEP-as-pattern IF multi-seller is in scope** (§6 Q1) |

---

### 5.5 CMS, Backoffice, Search & i18n Architecture

Activation was verified against `config/localextensions.xml` — notably `search-services` is present on disk but **not activated**; classic `solrfacetsearch` + `adaptivesearch` is the running stack.

#### 5.5.1 CMS: page→slot→component, already proven headless

`CMSSite` (extends `BaseSite`) owns a `ContentCatalog` — content is versioned with the exact same staged/live + sync mechanism as products (§5.2.1). `PageTemplate` declares named slots and valid component types per slot; `AbstractPage` subtypes (`ContentPage`/`ProductPage`/`CategoryPage`) are **bound to catalog object types, not fixed URLs** — the CMS resolves "the page for this product" contextually, exactly what a headless PDP/PLP needs. Components range from typed (`CMSParagraphComponent`, `CMSImageComponent`, `CMSLinkComponent`) to the catch-all **`CMSFlexComponent`** (a `flexType` + payload — new content-block kinds without a backend deploy). `AbstractRestriction` subtypes (category/product/user/usergroup/time/campaign) gate visibility at render time — a targeting layer bolted onto content. `CMSVersion` + approval workflow gate publishing; `PreviewData`/`previewwebservices` support "view staged content as user X on date Y."

**Headless delivery is concretely proven**: `cmsocc`'s `PageController`/`ComponentController` (`GET /{baseSiteId}/cms/pages?pageLabelOrId=...` → page → ordered slots → typed component JSON; `GET /cms/components?componentIds=...`) is a near-drop-in contract for the new Angular storefront. **Authoring** goes through a separate richer surface (`cmswebservices`) consumed by **SmartEdit — SAP's own Angular SPA admin**, which is direct precedent that "custom Angular admin over an authoring REST API" works on this model.

#### 5.5.2 Search: declarative field→facet→boost model over Solr

`SolrIndexedType` maps a `ComposedType` to a core (with pluggable identity/value providers and variant grouping); each `SolrIndexedProperty` independently declares: facet (with `facetType` Refine / MultiSelectAnd / MultiSelectOr), sortable, multi-value, localized, currency-aware, **`categoryField`/`classAttributeAssignment`** (classification-EAV-driven **dynamic facets per category** — "Sleeve Length" appears only for tops; exactly how fashion facets behave), free-text tuning per field (boost, fuzzy, wildcard, phrase+slop), spellcheck/autocomplete inclusion, and numeric/price range bucketing (`SolrValueRangeSet`). Synonyms, stopwords, and keyword redirects are managed per language. Indexing jobs cover full, incremental, and near-real-time hot updates. **`adaptivesearch`** adds a business-user merchandising layer (boost/bury/pin, per-category facet overrides) above the raw config.

**KEEP the declarative model as a pattern, TRANSFORM to Elasticsearch/OpenSearch** — the property flags map cleanly onto index mappings + aggregations, and the classification EAV (§5.2.3) should be the single source of truth feeding both PDP spec tables and facets. Adaptive-search-style merchandising is a phase-2 layer.

#### 5.5.3 i18n

OOTB i18n is localized attributes (per-language values on any itemtype, the `localized:` mechanism) plus static `.properties` bundles. For a Hindi/English/regional-language platform, the target needs more than the OOTB baseline: a DB-backed label store (editable without redeploy) and a translation workflow (machine-translate → human-approve → publish) are recommended as net-new design, with localized attributes' per-locale-value shape carried over into the schema (`ProductTranslation`-style companion tables rather than N nullable columns).

#### 5.5.4 Assisted-service: session impersonation, not a persisted entity

`AssistedServiceSession` is a session-scoped POJO holding the real agent identity + original authorities (privilege doesn't escalate during emulation) + the emulated customer. Flow: launch ASM → agent login → `emulateCustomer(uid, cartId)`; thereafter all customer-scoped calls operate as the customer while the security principal remains the agent — enabling audit and agent-scoped emulation policies. Also supports **binding an anonymous cart to an identified customer** without emulation (phone support finishing a guest order). Customer 360 is assembled from a **pluggable section/fragment provider registry**. **KEEP the pattern** — reimplement as a Spring Security "act-as" mechanism (OAuth on-behalf-of / JWT act-as claims), keep the fragment-registry idea for the agent dashboard.

#### 5.5.5 Backoffice: replace wholesale; use as the admin-capability checklist

The Cockpit framework (`backoffice`/`platformbackoffice`/`pcmbackoffice` + per-domain backoffice modules) is REPLACE-wholesale, but its module composition enumerates exactly what the new Angular admin must cover: catalog/product/variant/media/pricing management (pcmbackoffice), CMS authoring (SmartEdit's role), search config + merchandising, promotion rule building + coupon management, customer support + ASM, order/ticket management, multi-site config, media processing, data patching/ops.

#### 5.5.6 Classification: CMS/Search/Admin

| Component | Verdict |
|---|---|
| CMS page/slot/component/restriction model, staged-live | **KEEP pattern, TRANSFORM implementation** |
| CMS delivery API shape (`cmsocc`) | **KEEP pattern** |
| Authoring/delivery API split + SmartEdit precedent | **TRANSFORM** — keep the split; the new Angular admin replaces SmartEdit |
| `CMSFlexComponent` generic component pattern | **KEEP pattern** — deliberate choice needed on typed-vs-flex (§6 Q16) |
| Preview-as-user | **KEEP pattern** |
| Solr indexed-type/property/facet model | **KEEP pattern, TRANSFORM to ES/OpenSearch** |
| Classification-driven dynamic per-category facets | **KEEP pattern** — core fashion requirement |
| Adaptive-search merchandising | **KEEP pattern (phase 2)** |
| Inactive `search-services` modules | **DROP** |
| Localized-attribute i18n shape | **KEEP pattern**; richer translation workflow is net-new design |
| Assisted-service impersonation + Customer 360 fragment registry | **KEEP pattern** |
| Backoffice/Cockpit framework | **REPLACE** with custom Angular admin (capability checklist above) |

---

## 6. Consolidated Open Questions for the Architect

These decisions materially reshape the ERD, bounded-context boundaries, and roadmap — resolving them is the gate to Phase 3.

**Scope & business model**
1. Single-seller or multi-vendor marketplace? (Determines whether the `marketplace` module's vendor/commission/consignment model is a core requirement.)
2. Is a future B2B/wholesale channel likely enough to reserve schema room now (nullable `organization_id`, `AWAITING_APPROVAL` status) while deferring the org/approval engine?
3. Which Indian PSP(s) (Razorpay/PayU/Cashfree/PhonePe/aggregator)? Determines the adapter contract and whether auth/capture stay staged (cards) or collapse (UPI/wallets) — which simplifies the fulfilment saga materially.

**Data model shape**
4. Variant SKU identity: independent priceable/stockable entity per size×color, or style-level pricing/stock with variant deltas?
5. Attribute templates global, or scoped per category/product-type (a "Saree" needs different attributes than a "Sneaker")?
6. Multi-store catalog topology: shared master catalog with per-store overlays, or separate catalogs per brand?
7. Is "multi-store" shared-infra multi-brand, or fully isolated multi-tenant? (Changes context-isolation design fundamentally.)

**Process & durability**
8. Order-state philosophy: denormalized status enum as read-model over an authoritative workflow state (the hybris split), or fully event-sourced?
9. Does the fulfilment saga need to survive days (warehouse/pickup waits) — favoring a persisted orchestrator (Spring State Machine with DB state, or Temporal/Camunda) over pure Kafka-consumer transitions?
10. Multi-warehouse split-shipment at launch, or single-consignment-per-order for v1?
11. Is a full staged/live publish pipeline (catalog + content) needed at launch, or is "always-live with an approval flag" enough for v1? **The single biggest complexity lever in the whole system.**
12. Returns: the OOTB `return-process.xml`/`warehousing` return flows were not deep-dived — needs its own pass before the order-status model is finalized, given India's high fashion-return rates.

**Operational**
13. Webhook volume / exactly-once requirements — DB-unique-constraint dedup vs. Kafka transactional guarantees?
14. Business-editable UI copy without redeploy — actual requirement or nice-to-have?
15. India data-residency constraints (external AI/translation API calls, customer PII in agent dashboards)?
16. Search backend (Elasticsearch/OpenSearch/managed) and CMS component philosophy (typed-and-safe vs. flex/JSON-and-fast)?
17. Assisted-service in MVP or phase 2? (Impersonation audit/consent implications worth scoping early.)
18. Guest checkout at launch? (Nullable customer FK + secure order-lookup token in the schema.)

---

## 7. What's Deliberately Not Here Yet

Per the master brief's rule 11, the following are the next deliverables **after this document and its open questions are reviewed** — building them first would bake in assumptions you may overturn:

- **E. Database ERD** — normalized PostgreSQL schemas per bounded context, shaped directly by §6 Q4–Q7 and Q11.
- **Phase 3 (final bounded-context/service-boundary design)** — §2 is the input; the monolith-vs-services granularity call (the brief itself warns against a microservice per itemtype) needs Q1/Q7 answered.
- **I. Migration roadmap** — since no source *data* migrates (new vertical, new data), this becomes a **build roadmap**: which context to stand up first (dependency order from §3 suggests Catalog+Pricing → Cart/Checkout/Order → Promotions → CMS/Search → admin), plus the capability-parity checklist per context.
- **J. Implementation plan** — sequencing and test strategy (Phase 10's unit/repository/service/API/scenario test matrix), downstream of the roadmap.

**Supporting detail files** delivered alongside: `phase1-full-extension-registry.md` (all 39 in-scope thematic-group tables; note it also contains the out-of-scope `bin/custom` tables, which can be ignored), `phase1-2-catalog-product-pricing.md`, `phase1-2-customer-cart-checkout-order.md`, `phase1-2-payment-integration-fulfilment.md`, `phase1-2-cms-backoffice-search-translation.md` — the per-domain dives, written before `bin/custom` was descoped, so custom-extension references in them should be read as historical context only.
