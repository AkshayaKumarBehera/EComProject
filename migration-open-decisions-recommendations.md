# Open Decisions — Recommendations

Seven decisions, each with a recommendation, the reasoning, the cost of being
wrong, and what to do this week. Six were left open by the migration analysis;
the seventh — the target cloud — was never asked, and this document had quietly
assumed an answer to it.

They are not independent. Three dependencies matter:

- **Q9 (saga durability) supplies Q16a (search indexing).** The transactional
  outbox that makes order workflows durable is the same mechanism that keeps the
  search index consistent. Decide Q9 first; Q16a inherits it.
- **Q18 (target cloud) decides Q16a (search engine).** There is no managed
  OpenSearch on Azure and no first-party Elasticsearch on AWS, so the engine is a
  consequence of the hosting decision rather than an independent choice. Decide
  Q18 first.
- **Q10 (split shipment) constrains Q3 (PSP).** Split consignments produce
  separate GST invoices and therefore separate partial refunds, so the PSP's
  partial-refund and settlement-reconciliation APIs must be evaluated against the
  split model, not against a one-parcel assumption.

| # | Decision | Recommendation | Wave |
|---|---|---|---|
| Q3 | PSP | Razorpay primary, second PA behind an owned port; one MID per brand; **start onboarding now** | Procurement now, build Wave 3 |
| Q16a | Search | Outbox-fed index. **Engine follows the cloud — Q18 must be settled first** | Wave 4 |
| Q16b | CMS | Typed envelope + JSON-Schema-validated JSONB payload; build, don't buy | Wave 4 |
| Q9 | Saga durability | PostgreSQL outbox + orchestrated saga table. **No Kafka in Wave 2** | Wave 2 |
| Q10 | Split shipment | Model consignments from day one; single-DC allocation until Wave 4 | Model Wave 2, allocate Wave 4 |
| Q17 | Assisted service | Do not port ASM. Purpose-built CS console | Wave 5 |
| **Q18** | **Target cloud** | **Open. Nothing has decided it, and several decisions depend on it** | **Decide now** |

---

## Q3 — Payment service provider

**Recommendation:** Razorpay as the primary payment aggregator, integrated behind
a `PaymentGateway` port you own, with a second authorized PA (Cashfree or PayU)
implemented against the same port before go-live.

**Why this has the longest lead time — and it is not engineering.** Onboarding an
RBI-authorized payment aggregator requires entity KYC, a compliance review of the
site and policies, and penny-drop verification of the settlement account. For a
multi-brand platform you will likely need a separate merchant ID per brand, since
settlement must land in the entity that made the sale. That is a legal and
procurement timeline measured in weeks, and it runs independently of the build.
Start it now, in parallel with Wave 2.

**Why two PSPs behind one port.** In India, payment success rates fluctuate
materially by instrument, issuing bank and time of day — UPI in particular. A
single PA means those dips land directly on conversion with no recourse. You do
not need routing intelligence on day one; you need the *seam*, so that adding a
second provider later is a new implementation of an existing interface rather
than a re-architecture of checkout.

**Scope reductions to lock in early:**

- **Never touch card data.** Use hosted checkout or the PSP's SDK so tokenization
  is the PSP's obligation under the RBI card-on-file rules. This keeps you in the
  lightest PCI-DSS self-assessment category and removes an entire class of audit.
- **Instruments to support at launch:** UPI (intent and collect), cards, net
  banking, wallets, COD. UPI dominates Indian e-commerce by transaction count, so
  UPI failure handling deserves more test coverage than cards.
- **COD is a payment method with an inventory problem.** Return-to-origin rates on
  COD fashion orders are high enough that COD eligibility rules (pin code, order
  value, customer history) belong in the design from the start, not bolted on.

**Cost of getting it wrong:** a direct PSP integration without the port is roughly
a quarter's rework across checkout, refunds and reconciliation, and it is the
kind of rework that cannot be done incrementally because payment state is
in-flight the whole time.

### Resolved: one merchant ID per brand

Confirmed — each brand settles to its own bank account, so each brand needs its
own merchant ID. This is not a configuration detail; it changes the shape of the
payment module and of invoicing.

**Introduce `legal_entity` as a first-class table**, with `store` referencing it:

```
legal_entity(id, code, legal_name, gstin, pan, registered_address,
             settlement_account_ref, invoice_series_prefix)
store(..., legal_entity_id → legal_entity(id))
```

This is correct whether the brands are separate registered companies or one
company with separate settlement accounts — in the latter case the table simply
has fewer rows. Deriving any of it from the store record instead would work
until the first brand is sold, restructured or spun out.

**Freeze the merchant ID on the order.** Resolve the MID from store configuration
at order placement and persist it on the order. Do not re-resolve it at refund
time: a configuration change while a refund is pending would attempt to return
funds from an account that never received them, and that failure surfaces weeks
later in reconciliation rather than at the point of the mistake.

**Consequences to design in now, all cheap at this stage:**

- **Refunds route to the originating MID.** Non-negotiable — the funds are in
  that settlement account and no other.
- **Webhook verification uses a per-MID secret.** Use a store-scoped endpoint
  (`/webhooks/payments/{storeCode}`) so the correct signing secret is selected
  before verification, rather than trying each configured secret in turn.
- **Reconciliation runs per entity.** Settlement reports arrive per account, so
  the recon job iterates entities rather than assuming one ledger.
- **GST invoice numbering is scoped per GSTIN.** A sequential, unique series per
  GSTIN per financial year is a statutory requirement, so invoice-number
  generation must be keyed on `legal_entity` plus financial year and must be
  concurrency-safe — a counter row with a lock, or a sequence per entity per
  year. A single global invoice sequence would be non-compliant.
- **Where e-invoicing applies, registration is per GSTIN**, with separate
  credentials per entity. Worth confirming with finance which entities cross the
  turnover threshold.
- **No cross-brand cart.** If brands are distinct sellers, a single cart spanning
  two of them cannot become one order — it would need one invoice per entity. The
  store-scoped cart already assumed in the architecture is therefore a
  requirement, not a simplification.

**The onboarding timeline now multiplies by the number of brands.** Each entity
needs its own KYC and compliance review, and they can be submitted in parallel but
are approved independently. This is the single strongest reason to start this
week.

**Do this week:** begin PA onboarding for every brand entity in parallel; request
sandbox credentials per MID; have finance confirm the GSTIN per brand so invoice
series scoping can be settled before Wave 3.

---

## Q16a — Search backend

**Recommendation:** an index fed from the transactional outbox. **The engine is
decided by Q18 (target cloud), not on its own merits.**

**Correction to the earlier version of this document.** This section previously
read "AWS OpenSearch Service" as though it were settled. That was written without
establishing which cloud the new platform will run on, and it presumed AWS. The
incumbent estate is Azure — SAP Commerce Cloud is hosted there, and the extension
registry is full of `azurecloud`, `azurecloudhotfolder` and Azure OpenAI. Nothing
in the migration analysis actually decides where the replacement goes.

**Why hosting decides the engine.** There is no managed OpenSearch on Azure.
Amazon OpenSearch Service is AWS-only; on Azure the choices are self-managing
OpenSearch on AKS or a third party such as Aiven. Elastic, by contrast, is an
Azure Native ISV Service: provisioned from the Azure portal, billed through the
existing agreement, integrated with Entra ID and Private Link.

| Target cloud | Engine | Why |
|---|---|---|
| Azure | Elasticsearch (Elastic Cloud) | The only managed option. The alternative is operating a stateful cluster yourself during the riskiest phase of the migration |
| AWS | Amazon OpenSearch Service | First-party, IAM- and VPC-integrated, cheaper for comparable capacity |

**A second correction: licensing no longer separates them.** The earlier text said
Apache 2.0 "avoids the SSPL question". Since August 2024 Elasticsearch is also
offered under **AGPLv3**, which is OSI-approved. For a retailer running stock
Elasticsearch as an internal backend — not modifying it, not offering it as a
service — the AGPL obligations are effectively nil.

The honest caveat is organisational rather than legal: AGPL still makes legal
teams flinch, and "counsel needs six weeks" is a real cost even when the review
comes back clean. If legal review is slow, Apache 2.0 buys calendar time. That is
a procurement argument, not a technical one.

**What genuinely does not differentiate them.** Both are Lucene. For the thing
that actually decides search quality here, they are the same product in different
packaging: custom analyzers, synonym dictionaries, phonetic matching, typo
tolerance and facet aggregations behave identically.

**The requirement that actually matters is spelling, not relevance.** Indian
fashion vocabulary has severe orthographic variance — *chikankari* has many
common spellings, *kurti*/*kurta*/*kurthi* are used interchangeably, and a
significant share of queries are Hinglish transliterations. That makes custom
analysers, synonyms and typo tolerance the primary requirement, and both engines
give full control of the analysis chain. A hosted search-as-a-service gives less,
at a price that scales with query volume — and fashion has a high browse-to-buy
ratio, so query volume is the worst possible billing axis.

Elasticsearch has moved faster on semantic and vector search since the fork
(ELSER, `semantic_text`, improved quantization). Genuinely ahead, and genuinely
irrelevant at the current catalogue size. Revisit if semantic or visual search
becomes a priority.

**A point deliberately underweighted.** `spring-data-elasticsearch` is
Spring-team maintained and version-aligned with Boot, while
`spring-data-opensearch` is a community fork that lags. That sounds decisive for
a Spring Boot application, but Spring Data is the wrong tool for search either
way: search queries are not CRUD, and the indexer writes documents from the
outbox. A thin official client fits better and neutralises the difference.

**Do not index by dual-write.** Write catalogue changes and an outbox row in one
transaction; an indexer consumes the outbox. Dual-writing to PostgreSQL and the
index produces silent divergence that nobody notices until a merchandiser swears
a product is live and it is not in search.

**Status of the pipeline.** The prerequisite is already built. `catalog`,
`pricing` and `inventory` emit `ProductChanged`, `ProductPublished`,
`ProductUnpublished`, `PriceChanged` and `StockChanged` against the `PRODUCT`
aggregate, coalesced per transaction and written in the same transaction as the
change. Unconsumed events retire cleanly and their rows are retained.

**Backfill is not outbox replay.** Seed and migration data is written by SQL that
bypasses the services, so it emitted no events. An indexer bootstraps with a full
read from the database and then starts consuming.

**Why the engine choice is low-stakes.** The document schema, the analysis chain
and the indexing pipeline are the work, and they are identical either way. The
indexer sits behind the outbox and a port; swapping engines later is a new
implementation, not a re-architecture.

**Use PostgreSQL full-text search for the admin console**, not the index.
Back-office product lookup needs neither facets nor typo tolerance, and keeping
it in PostgreSQL means the admin tool never breaks while the index is rebuilding.

**When to build it at all.** Not yet. At the current catalogue size PostgreSQL
handles this: `pg_trgm` gives real typo tolerance, `unaccent` plus a synonym
table covers most of the orthographic variance, and the facet rail already works
off `attribute_definition.facetable` with correct counts. Pull the trigger when
the catalogue reaches the tens of thousands, or when search analytics show
null-result queries costing conversion.

**Cost of being wrong:** low. The seam is already cut.

---

## Q16b — CMS: typed vs flexible

**Recommendation:** a typed *envelope* with a schema-validated JSONB *payload*.
Build it; do not buy a headless CMS yet.

```
cms_component_type(code, json_schema JSONB, version)
cms_component(id, type_code, store_id, slot_id, position,
              payload JSONB, status, valid_from, valid_to)
```

Validate the payload against the registered JSON Schema **on write**, so invalid
content cannot be saved. Angular resolves `type_code` through a component
registry to a lazily-loaded standalone component.

**Why not fully typed, SAP-style.** SAP models every CMS component as its own
ComposedType with its own table. Adding a campaign component means a migration, a
Java class, a converter and a frontend mapping — which is precisely why marketing
teams stop asking the platform team and start hard-coding banners into
templates. In fashion, campaign content changes weekly. A migration per content
type is a permanent tax on the fastest-moving part of the business.

**Why not fully schemaless.** Unvalidated JSON moves the failure from write time
to render time, which means the first person to discover a broken component is a
customer. Schema-on-write gives you the guarantee where it is worth having,
without the migration.

**Why build rather than buy.** A headless CMS is another vendor, another identity
model, another cache-invalidation path, and another integration to keep alive
through the migration. The content needs here are commerce-adjacent — banners,
edits, lookbooks, PDP tabs — not long-form editorial with complex workflow. The
model above is roughly two weeks of work.

**Revisit if** you hire a content team of more than about five people, or you
need multi-market editorial workflow with translation management. At that point
a fashion-oriented headless CMS earns its cost, and the typed envelope keeps the
commerce-owned slots regardless.

---

## Q9 — Saga durability

**Recommendation:** a transactional outbox in PostgreSQL as the durability
primitive, plus an explicitly persisted orchestrated saga for the order flow.
Introduce no message broker in Wave 2.

```
outbox_event(id, aggregate_type, aggregate_id, event_type, payload JSONB,
             created_at, processed_at, attempts, next_attempt_at)
order_saga(order_id, state, step_states JSONB, updated_at)
```

**The reason this is smaller than it looks:** it is a modular monolith on one
database. Most of what distributed systems need sagas for — inventory
reservation, order creation, entry allocation — is a single ACID transaction
here. The genuinely asynchronous, genuinely failure-prone steps are the ones that
leave the process: payment authorization, courier dispatch, notification,
search indexing. That is four steps, not forty, and an orchestrated state machine
you can read in one file is more operable than choreography spread across
consumers.

**Requirements to hold to:**

- The outbox row is written **in the same transaction** as the business change.
  This is the entire point; it is what makes "the order was placed but the email
  never sent" impossible rather than rare.
- Every outbound call carries an **idempotency key**, because the outbox is
  at-least-once by construction.
- Every saga step declares its **compensation** — release the inventory
  reservation, void the payment authorization — and compensations must themselves
  be idempotent. The inventory release built in Wave 1 already is.

**Why not Kafka yet.** Kafka earns its operational cost when there is a consumer
you do not own, or when outbox polling becomes a throughput bottleneck. Neither
is true in Wave 2. Adding it now means running a broker through the highest-risk
phase of the migration for benefits you cannot yet use. The outbox is also the
natural on-ramp: publishing outbox rows to Kafka later changes the dispatcher,
not the writers.

**Why not Temporal.** Genuinely well-suited to this problem, and worth revisiting
around Wave 5 if saga complexity grows — split shipments with partial returns is
where that tips. But it is another stateful cluster to operate, and operational
budget in year one is better spent on the payment and fulfilment integrations.

---

## Q10 — Split shipment

**Recommendation:** model consignments from day one. Keep allocation trivial —
one consignment per order, single DC — until Wave 4.

```
order → order_entry → consignment → consignment_entry
```

**This is not a scalability hedge; it is a tax-correctness requirement.** Under
GST, whether a sale attracts CGST+SGST or IGST depends on the supplier's location
relative to the delivery address. Shipping the same customer's order from a
Bangalore DC versus a Delhi DC produces a different tax split. The moment you
have two dispatch locations, "one shipment per order" is not a simplification —
it computes the wrong tax. Invoicing, e-invoice reference numbers where the
turnover threshold applies, and e-way bills are all per-consignment, not per-order.

**Fashion makes it structural on the returns side too.** Customers routinely
order several sizes intending to keep one. Partial returns, partial refunds and
partial cancellations are the normal case, not the exception. Returns must
therefore reference `consignment_entry`, not `order_entry` — otherwise you cannot
answer "which parcel did this item arrive in, and what tax was charged on it",
which is exactly what a refund needs to reverse.

**Cost asymmetry, which is the whole argument.** Carrying the consignment layer
now costs a handful of tables and some mapping. Retrofitting it later touches
order display, returns, refunds, invoicing, notifications, courier integration and
every order-related screen in the Angular app — and it must be done while live
orders are in flight. Cheap now, extremely expensive later.

**Wave 2 stays simple:** allocation creates exactly one consignment per order from
the default warehouse. Nothing downstream knows it is a special case. Wave 4 turns
on real multi-DC allocation and ship-from-store by changing the allocation
strategy alone.

---

## Q17 — Assisted service

**Recommendation:** do not port SAP's Assisted Service Module. Build a
purpose-built customer-service console in Wave 5, backed by the admin API.

**Why not ASM.** Its model is an agent assuming a customer's storefront session.
That is a session-hijack-shaped capability by design, and it is difficult to scope
tightly: an agent gets everything the customer has, not the subset the task needs.
Under the DPDP Act, access to customer personal data needs purpose limitation and
an audit trail, and "the agent was browsing as them" is a poor answer to a
regulator. It also means every storefront change must be re-tested through the
impersonation path.

**What customer service actually needs** in a fashion business is a short list:
look up an order, check courier status, initiate a return or exchange, issue a
refund or store credit, change a delivery address before dispatch, apply a
goodwill discount, resend an invoice. That is a focused internal tool with
per-action authorization and an audit log — smaller to build than ASM is to port,
and far easier to reason about.

**The higher-value integration is the helpdesk, not the storefront.** CS almost
certainly runs on Freshdesk, Zendesk or similar. Surfacing order context inside
the helpdesk — via a widget calling your admin API — removes more handling time
than a full agent storefront ever would, because it eliminates the tab-switch
rather than reproducing it.

**Resolved: phone-driven selling is not required.** Confirmed as out of scope, so
order-on-behalf is not a sales channel here and there is no reason to pull it
forward. The recommendation stands unchanged and unqualified: no ASM port, no
impersonation capability, and a purpose-built CS console in Wave 5.

Worth stating the consequence plainly, because it is a genuine scope reduction —
without order-on-behalf, the CS console needs no checkout, no cart manipulation
and no payment capture path. It is a read-mostly tool with a small set of
audited write actions, which is a materially smaller and safer thing to build.
If phone sales are ever introduced later, that is a new capability with its own
design, not a gap in this one.

---

## Q18 — Target cloud

**Status: open.** This is not a recommendation, it is a decision nobody has made
and which this document previously assumed.

**Why it surfaced.** Q16a was recorded as "AWS OpenSearch" without establishing
where the replacement platform runs. The incumbent is Azure. The two are not
compatible defaults: the managed search offering differs by cloud, and so does
almost everything else the platform will lean on.

**What depends on it**

| Decision | Azure | AWS |
|---|---|---|
| Search engine (Q16a) | Elasticsearch via Elastic Cloud | Amazon OpenSearch Service |
| Media storage | Blob Storage | S3 |
| CDN in front of media | Azure Front Door | CloudFront |
| PostgreSQL | Azure Database for PostgreSQL | RDS or Aurora |
| Secrets | Key Vault | Secrets Manager |
| Identity for staff SSO | Entra ID | IAM Identity Center |

`commerce.media.base-url` is already configuration rather than a hardcoded host,
so media survives either answer without a code change. The rest does not.

**What should actually decide it**

- **Where the enterprise agreement and committed spend already sit.** A migration
  is a poor moment to open a second cloud relationship, and committed-spend
  discounts are usually the largest single number in the comparison.
- **Which cloud the operations team can already run at 2am.** Not which is
  better — which one they have on-call experience with.
- **Data residency.** Both have Indian regions, so this constrains nothing
  further, but it should be recorded as satisfied rather than assumed.

**Cost of being wrong:** moderate and front-loaded. Nothing built so far is
cloud-specific — it is a Spring Boot application against PostgreSQL with
configurable media hosting — so the decision is still cheap. It stops being
cheap once infrastructure-as-code, networking and identity are established.

**Do this week:** confirm which cloud the enterprise agreement covers and who
would be on call. That answers Q16a as a consequence.

---

## Summary of immediate actions

Six of the seven are settled. Q16a is blocked on Q18, and Q18 is the one item
that costs nothing today and gets expensive quickly.

1. **Confirm the target cloud (Q18).** Which enterprise agreement covers it, and
   whose on-call rota would carry it. The incumbent SAP platform is on Azure and
   the replacement need not follow, but the choice should be made rather than
   inherited. It decides the search engine, media storage, the CDN, the managed
   PostgreSQL flavour, secrets, and staff SSO. Nothing built so far is
   cloud-specific, so the decision is still cheap.
2. **Start PA onboarding now, one per brand entity, in parallel.** Confirmed as
   one merchant ID per brand, so this is N independent approvals rather than one.
   The only item whose clock runs independently of engineering.
3. **Add to the Wave 2 schema:** `outbox_event`, the consignment layer, and
   `legal_entity` with `store` referencing it. All three are cheap now and
   disproportionately expensive to retrofit.
4. **Key invoice numbering on `legal_entity` + financial year** from the first
   line of invoicing code. A global sequence would be non-compliant and is
   painful to unwind once invoices exist.
5. **Have finance confirm the GSTIN per brand.** Not a blocker — the
   `legal_entity` model is correct either way — but it decides how many invoice
   series and e-invoicing registrations exist before Wave 3 planning closes.

### Decision log

| # | Decision | Outcome | Status |
|---|---|---|---|
| Q3 | PSP | Razorpay primary + second PA behind an owned port; **one MID per brand**; `legal_entity` introduced | Settled |
| Q16a | Search | Outbox-fed index; engine follows Q18 (Azure → Elasticsearch, AWS → OpenSearch) | **Blocked on Q18** |
| Q16b | CMS | Typed envelope + JSON-Schema-validated JSONB; build, not buy | Settled |
| Q9 | Saga durability | PostgreSQL outbox + persisted saga; no Kafka in Wave 2 | Settled |
| Q10 | Split shipment | Consignments modelled from day one; single-DC allocation until Wave 4 | Settled |
| Q17 | Assisted service | No ASM port, no order-on-behalf; CS console in Wave 5 | Settled |
| Q18 | Target cloud | Not decided. Was silently assumed to be AWS | **Open** |
