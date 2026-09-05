# Multi-Country & Multi-Store — How SAP's Apparel Store Actually Does It

Findings from `bin/modules/b2c-accelerator/apparelstore` and
`bin/modules/order-management/warehousing` in this repository, followed by a
recommended target model.

---

## 1. The headline finding: SAP's apparel store is *not* one website

This is worth stating first because it contradicts the usual assumption. The
apparel accelerator does not ship a single site with a country switcher in the
header. It ships **one CMSSite and one BaseStore per country**, routed by domain.

From `coredata/stores/apparel-uk/store.impex` and `apparel-de/store.impex`:

| | apparel-uk | apparel-de |
|---|---|---|
| CMSSite uid | `apparel-uk` | `apparel-de` |
| BaseStore uid | `apparel-uk` | `apparel-de` |
| Currencies | `GBP` | `EUR` |
| Languages | `en` | `de` |
| `deliveryCountries` | `$unitedKingdom` | `$europeNotUK` |
| `billingCountries` | UK, EU, CN, JP, VN, HK, KR, US, TW, MO | same |
| `pickupInStoreMode` | `BUY_AND_COLLECT` | `DISABLED` |
| Tax group | `uk-taxes` | German equivalent |
| Product catalog | `apparelProductCatalog` — **shared** | `apparelProductCatalog` — **shared** |
| Content catalog | `apparel-ukContentCatalog` | `apparel-deContentCatalog` |

Routing is by URL pattern on the CMSSite, not by a switcher:

```
(?i)^https?://apparel\.uk\.[^/]+(|/.*|\?.*)$
(?i)^https?://apparel\.de\.[^/]+(|/.*|\?.*)$
```

Searching the apparel sample data for a country or site selector component turns
up nothing — there is a `StoreFinderComponent` (the physical store locator) and
language/currency selectors *within* a site, but no site switcher. Changing
country in SAP's apparel model means navigating to a different host.

Note also that `pickupInStoreMode` is `BUY_AND_COLLECT` for UK and `DISABLED` for
DE. Capability differs per country, which is exactly why they were modelled as
separate stores.

### SAP does support the other model — apparel just doesn't use it

`BaseStore.deliveryCountries`, `currencies` and `languages` are all *collections*.
A single BaseStore can legitimately serve many countries with several currencies.
The apparel sample sets `deliveryCountries` to a single country per store because
tax group, delivery modes, pickup capability and content all differ per country,
and one BaseStore carries exactly one of each.

So the real constraint is: **anything that varies per country and is
single-valued on BaseStore forces a store split.** Tax group is the one that
usually decides it.

---

## 2. Physical stores and warehouses — this part SAP models well

Your Kolkata / Bhubaneswar requirement is close to exactly what the apparel
sample does. Two distinct concepts, deliberately separated:

- **`PointOfService`** — a physical location. Has `address`, `latitude`,
  `longitude`, `openingSchedule`, `features`, `basestore`, and a `type` of
  `STORE` or `WAREHOUSE`.
- **`Warehouse`** — a stock-holding location. Stock levels hang off this, not off
  the PointOfService.

They are joined many-to-many by `PoS2WarehouseRel`.

In the UK sample data both kinds exist side by side:

```
# Regional distribution centres — PointOfService of type WAREHOUSE
;ap_warehouse_s;Warehouse South;ap_warehouse_s;...
;ap_warehouse_e;Warehouse East; ap_warehouse_e;...
;ap_warehouse_w;Warehouse West; ap_warehouse_w;...
;ap_warehouse_n;Warehouse North;ap_warehouse_n;...

# Retail stores — PointOfService of type STORE, each with its own Warehouse
;Bedford;STORE;addr1;52,13651;-0,47238;...;buyOnlinePickupInStore;...
;Cambridge Museum;STORE;addr6;52,200782;0,119287;...;buyOnlinePickupInStore;...

INSERT_UPDATE Warehouse;code[unique=true];vendor(code);default[default='false']
;Bedford
;Cambridge Museum
;Birmingham Park
...
```

So each retail store has a warehouse of the same name holding its own stock —
precisely the model you described for Park Street, Garia, Salt Lake.

The BaseStore then owns the set of locations it may source from:

```
INSERT_UPDATE BaseStore2WarehouseRel;source(uid);target(code)
;apparel-uk;ap_warehouse_s
;apparel-uk;ap_warehouse_e
;apparel-uk;ap_warehouse_w
;apparel-uk;ap_warehouse_n

INSERT_UPDATE BaseStore;uid[unique=true];defaultDeliveryOrigin(name)
;apparel-uk;ap_warehouse_e
```

`Warehouse` is extended by the OMS module with the attributes sourcing needs:

```xml
<itemtype code="Warehouse" autocreate="false" generate="false">
  <attribute type="java.lang.Integer" qualifier="priority"/>
  <attribute type="java.lang.Double"  qualifier="score"/>
  <attribute type="java.lang.Boolean" qualifier="isAllowRestock"/>
  <attribute type="boolean"           qualifier="external"/>
</itemtype>
```

---

## 3. How the consignment is actually sourced

This is the `warehousing` module (SAP Order Management). The flow at order
placement is: **filter candidate locations → score them → group entries →
allocate → create one consignment per sourcing result.**

### Filters — which locations are even eligible

From `warehousing-spring.xml`:

| Filter | Purpose |
|---|---|
| `AvailabilitySourcingLocationFilter` | drops locations without stock |
| `DeliveryCountrySourcingLocationFilter` | drops locations that cannot serve the delivery country |
| `PickupSourcingLocationFilter` | restricts to the chosen store when the order is click-and-collect |

`SourcingBan` (via `Warehouse2SourcingBanRelation`) lets ops temporarily exclude a
location — used when a store is short-staffed, stocktaking, or repeatedly failing
to fulfil.

### Scoring — a weighted model, configurable per store

`SourcingConfig` is attached to BaseStores through
`BaseStore2SourcingConfigRelation`, and carries four weights:

```xml
<itemtype code="SourcingConfig">
  <attribute qualifier="distanceWeightFactor">   <defaultvalue>50</defaultvalue>
  <attribute qualifier="allocationWeightFactor"> <defaultvalue>30</defaultvalue>
  <attribute qualifier="priorityWeightFactor">   <defaultvalue>20</defaultvalue>
  <attribute qualifier="scoreWeightFactor">      <defaultvalue>0</defaultvalue>
</itemtype>
```

Three populators supply the inputs — `DistanceSourcingLocationPopulator`
(geo distance to the delivery address), `AvailabilitySourcingLocationPopulator`
(available-to-promise quantity) and `PrioritySourcingLocationPopulator`
(`Warehouse.priority`). The defaults say the intended behaviour plainly:
**distance dominates, then how much stock the location holds, then a manual
priority override.**

### Allocation and consignments

`defaultSourcingService` composes `sourcingFilterProcessor`,
`orderEntryGroupingService`, `orderEntryMatchers`, `sourcingStrategyService` and
`sourcingResultFactory`. Each sourcing result becomes a `Consignment` bound to
one warehouse; `AllocationEvent extends InventoryEvent` records the stock
movement. A three-line order whose stock sits in two stores produces two
consignments, each shipping independently.

**This is the mechanism you described, and it already exists in the source
system.** It is a KEEP-and-TRANSFORM capability, not a net-new build.

---

## 4. The terminology trap

Your requirement says "multi-store", meaning physical retail stores. SAP's
`BaseStore` means something entirely different — a *selling context* (catalog,
currency, tax, delivery modes, payment provider). Physical stores are
`PointOfService`.

The platform being built has the same split already, and the names need pinning
down before Wave 2 or this will cause real bugs:

| Concept | SAP | This platform | Meaning |
|---|---|---|---|
| Selling channel | `BaseStore` + `CMSSite` | `store` | brand × market; owns currency, tax, MID |
| Stock-holding location | `Warehouse` | `warehouse` | what `stock_level` points at |
| Physical retail location | `PointOfService` type `STORE` | *(to add)* `retail_store` | address, hours, pickup, store locator |

The `store` table already built is the **selling channel**, not a shop in
Kolkata. Wave 2 should add `retail_store` rather than overloading it.

---

## 5. Recommended target model

### 5.1 One website, not one site per country

Your requirement is a single website with a country switcher, and I'd follow it
rather than copying SAP here — but with the country in the **URL path**, not
hidden in a session:

```
/in/women/kurtas/...      market = IN
/ae/women/kurtas/...      market = AE
```

Reasons for the path rather than a cookie or header: search engines need
distinct, crawlable URLs per market with `hreflang` annotations, and a
session-only country produces one URL serving different content to different
users — which is both an SEO problem and a caching problem.

Reasons for one site rather than SAP's domain-per-country: a single Angular
deployment, one CMS content tree with per-market overrides, and one set of
integration endpoints. SAP pays for the split with duplicated CMS, duplicated
store configuration and N deployments; the apparel sample has two of everything.

`StoreContext` already resolves per request and is already mandatory in the
catalog reads — it extends naturally from `storeCode` to `(market, storeCode)`.

### 5.2 Location model

Evolve what exists rather than replacing it:

```
market(code, currency, default_locale, tax_regime, active)
store(..., market_code → market, legal_entity_id → legal_entity)

warehouse(
  id, code, name,
  type          -- DC | RETAIL_STORE | PARTNER
  state_code,               -- CRITICAL for GST, see 5.4
  gst_registration_id → gst_registration(id),
  latitude, longitude,
  priority INT, score NUMERIC,   -- mirrors SAP's sourcing inputs
  active, sourcing_enabled
)

retail_store(              -- 1:1 with a RETAIL_STORE warehouse
  warehouse_id → warehouse(id),
  display_name, address_id, opening_schedule,
  pickup_enabled, phone, photos
)

store_warehouse(store_id, warehouse_id)   -- which locations a channel may source from
```

Keeping stock on `warehouse` and customer-facing attributes on `retail_store`
avoids SAP's awkward `PointOfService` with `type=WAREHOUSE`, where a distribution
centre carries null opening hours and null store photos.

### 5.3 Sourcing service — ship-from-store

**Confirmed: stores hold their own stock, orders source against store stock, and
the sourcing store dispatches to the customer.** Store staff do not operate the
shipping themselves — a courier collects from the store — but the store is the
dispatch *origin*, which makes it a first-class sourcing candidate alongside the
DCs.

This is SAP's full sourcing model, and porting its shape is the right call. Model
the capabilities as explicit flags rather than inferring them from location type:

```
warehouse.ships_orders   BOOLEAN   -- can dispatch to a customer address
warehouse.pickup_enabled BOOLEAN   -- customers can collect here
```

(These two already existed in the V1 schema under these names; V2 added
`sourcing_enabled` and `sourcing_banned_until` alongside them.)

Both are `true` for retail stores. The flags still earn their place: a newly
opened store, one being refitted, or one whose stock accuracy is not yet trusted
can be taken out of delivery sourcing without code changes.

**Filters (eligibility):**
- stock available (reuse the Wave 1 `available = on_hand − reserved − safety_stock`)
- location serves the delivery market
- **the destination pin code is serviceable by a courier that collects from
  *this origin*** — serviceability is origin-dependent once there are many
  origins, not a single global lookup
- **COD serviceable** from this origin, when the order is COD
- location active and not sourcing-banned

**Score (weighted — SAP's defaults are a sound starting point):**

| Factor | Weight | Why |
|---|---:|---|
| distance to delivery pin code | 50 | the entire point of ship-from-store is a shorter, cheaper, faster last mile |
| available quantity | 30 | prefer locations that can serve the whole line, avoiding needless splits |
| manual priority | 20 | ops override: clear ageing stock, protect a flagship's floor stock |
| reliability score | 0 → raise later | populate once accept/reject and dispatch-SLA data exists |

**Then:** group entries → allocate → one consignment per location.

#### DC-first, expressed as tiers rather than as a weight

**Confirmed: start DC-first and let merchandising tune it once real decline rates
exist.** Express that as an ordered tier list on the sourcing config, not as a
scoring penalty:

```
sourcing_config(store_id, tiers)   -- [["DC"], ["RETAIL_STORE"]]
```

Evaluate tier 1 completely; fall through to tier 2 only for lines tier 1 cannot
fulfil. Inside a tier, rank by the weighted score above.

Tiers rather than a penalty weight because "DC-first" is a categorical
preference, and blending it into a numeric score makes the outcome hard for ops
to predict or explain — a store would sometimes beat a DC depending on distance,
which is not what was asked for. Tuning later is then a config change:
`[["DC","RETAIL_STORE"]]` with a location-type weight blends the two once decline
rates justify it.

#### Courier serviceability is a lane, not a flag

**Confirmed: courier partners are location-specific, based on service
availability.** That makes serviceability a property of the *lane* — origin plus
destination — rather than of the destination alone, which is the assumption most
storefronts start with and later have to unpick.

```
courier_partner(id, code, name, active)

courier_pickup_location(courier_id, warehouse_id, active)
    -- does this courier run a pickup route to this store or DC at all?

courier_serviceability(courier_id, destination_pincode,
                       delivers_prepaid, delivers_cod,
                       reverse_pickup, tat_days)
```

Three things this shape gets right that a single serviceable/not flag does not:

- **COD is separate from prepaid.** A pin code frequently accepts prepaid delivery
  but not cash collection, and COD is a large share of Indian fashion orders.
- **Reverse pickup is separate again.** A courier may deliver somewhere it will not
  collect returns from — which matters because fashion return rates are high.
- **Pickup at the origin is its own question.** A courier serving a destination is
  useless if it does not collect from the store holding the stock.

Serviceability data arrives from courier feeds and drifts, so it needs an
ingestion job and a staleness policy. **Fail closed:** if a lane's data is missing
or stale, do not source from that origin. Accepting an order you cannot ship is
worse than sourcing it a little further away.

For sourcing performance, denormalise the join — sourcing evaluates this per
candidate location, per line:

```
origin_destination_serviceability(
    origin_warehouse_id, destination_pincode,
    cod_available, best_tat_days, preferred_courier_id)
```

refreshed from the raw feeds on a schedule. Sourcing then does one indexed lookup
per candidate instead of a three-way join.

#### The delivery promise and the sourcing engine must be the same code

This follows directly and is easy to get wrong. Indian storefronts show a pin-code
check on the product page — expected delivery date, COD availability — and that
promise is made *before* an origin has been chosen. If the PDP estimate and the
sourcing engine use different logic, the site will promise two-day delivery and
then source from a location that takes five.

Build one `FulfilmentPromiseService` used by both:

- **On the PDP and in the cart** it answers "given every origin holding stock, what
  is the best achievable date to this pin code, and is COD available?" — a
  sourcing dry run.
- **At order placement** the same evaluation selects the actual origin.

Keeping them as one component means the promise is falsifiable rather than
decorative, and it makes the DC-first tiering visible to the customer as an honest
date rather than an optimistic one.

#### The dominant risk: store stock accuracy

This is the failure mode that decides whether ship-from-store works. Retail store
inventory records are materially less accurate than DC records — returns reshelved
wrongly, unrecorded in-store sales, shrinkage. Sourcing an order to a store that
does not actually have the item produces a cancellation, which is worse for the
customer than never having offered it.

SAP anticipates exactly this, and the mechanisms are worth porting:

- **`SourcingBan`** (`Warehouse2SourcingBanRelation`) — exclude a location from
  sourcing temporarily. Essential during stocktakes, festival rushes and
  short-staffing.
- **`defaultTimedBanDeclineStrategy`** — a store that *declines* an allocated
  order is automatically banned from sourcing for a period. This is the
  self-healing loop: a store with drifted stock stops receiving orders instead of
  generating a stream of cancellations.

Design in from the start:

- **Explicit accept/reject with a deadline.** The store confirms it physically has
  the item. No confirmation within the window auto-rejects.
- **Automatic re-sourcing on rejection**, to the next-best location, before the
  customer is told anything. A cancellation should be the last resort, not the
  first consequence.
- **Higher `safety_stock` for stores than DCs.** The Wave 1 availability formula
  already subtracts it; stores simply need a larger buffer, because a walk-in
  customer can take the last unit at any moment.

#### Consequences of many origins

**Split consignments become normal rather than exceptional.** A three-line order
can legitimately source from three stores, producing three parcels, three
dispatches — and, because origins sit in different states, potentially three
invoices under different GSTINs with different tax splits. This is the strongest
possible justification for having modelled consignments from day one.

It also lands on the frontend: order detail must show multiple parcels with
independent tracking and separate invoices, and returns must be per consignment
entry. Design the order screens for N parcels even while Wave 2 always produces
one.

**Sourcing policy is a merchandising decision, not just an algorithm.** Whether to
prefer stores (clears floor stock, avoids markdown, shortens the last mile) or
prefer DCs (better pick accuracy, lower handling cost) should be configurable per
store channel rather than hard-coded. Start DC-first and let merchandising tune
it once real data exists.

**Reservations against store stock must be hard and immediate**, taken atomically
at order placement — which the Wave 1 conditional-decrement reservation already
does. What changes is the TTL: a hold awaiting store confirmation lasts hours,
not the minutes a cart hold lasts, so TTL must be configurable per reservation
type.

Keep Wave 2 trivial: one consignment from the default DC. The *model* must carry
the split from day one; the *algorithm* arrives in Wave 4.

### 5.4 The India-specific consequence that changes the design

**GST registration is per state, not per country.** A retailer with stores in
West Bengal and Odisha needs a GSTIN in each.

This has a direct and non-obvious consequence for your requirement:

> the shipment will happen from that store and accordingly the consignment will be created

The sourcing decision therefore determines **which legal registration issues the
invoice and how the tax splits**:

| Ships from | Ships to | Tax |
|---|---|---|
| Salt Lake, Kolkata (WB) | Kolkata customer (WB) | intra-state → CGST + SGST |
| Salt Lake, Kolkata (WB) | Bhubaneswar customer (OD) | inter-state → IGST |
| Patia, Bhubaneswar (OD) | Bhubaneswar customer (OD) | intra-state → CGST + SGST |

The same customer buying the same item gets a different tax composition
depending on which location the order is fulfilled from. So:

- `legal_entity` needs a child `gst_registration(legal_entity_id, state_code,
  gstin)`, and every `warehouse` references the registration for its state. The
  flat `legal_entity.gstin` from the payments decision is not sufficient once
  there are locations in multiple states.
- **Tax composition is finalised at consignment creation, after sourcing** — not
  in the cart.
- Invoice numbering series are per GSTIN, so per state, not merely per brand.
- E-way bills apply per consignment above the threshold for goods movement.

**Ship-from-store makes this unavoidable rather than occasional.** Every store
that dispatches is a supply origin, so **every state with a dispatching store
needs its own GST registration and its own invoice series**. With stores in West
Bengal and Odisha that is two registrations before a single DC is counted, and it
grows with the store footprint.

Two further consequences follow directly:

- **A single order can produce invoices under different GSTINs.** If one line
  ships from Salt Lake and another from Patia, the order carries two invoices
  with different seller registrations and, for the same customer, potentially
  different tax splits. Invoice numbering must therefore be allocated per
  consignment against the origin's registration — never per order.
- **E-way bills are generated per consignment from many origins**, above the
  applicable threshold, rather than from one central dispatch point.

**Why this does not break the storefront:** Indian B2C prices are GST-inclusive
(MRP), so the customer-facing total is stable regardless of which store ships.
Only the CGST/SGST-versus-IGST split on the invoice changes. The Wave 1
`DefaultTaxCalculator` already extracts tax from a gross amount rather than
adding it on, which is exactly the behaviour this requires — the displayed price
never moves, the breakdown is decided later.

---

## 6. Impact on the build plan

| Item | Wave | Note |
|---|---|---|
| `market` table; market in URL path; `StoreContext` carries market | 2 | Small now, pervasive later |
| `warehouse.state_code`, `gst_registration_id`, sourcing flags | 2 | Columns on an existing, tested table |
| `retail_store` + store locator data | 2 | Needed before click-and-collect |
| `gst_registration` per state; `warehouse → gst_registration` | 2 | Blocks correct invoicing |
| Consignment layer | 2 | Already agreed; this analysis reinforces it |
| Pin-code serviceability + COD serviceability | 3 | Needed before checkout goes live |
| Weighted sourcing engine (filters + scoring) | 4 | The main store-related build |
| Store order acceptance + auto re-sourcing on decline | 4 | Ships *with* sourcing, not after — see below |
| Origin-aware pin-code and COD serviceability | 3 | Serviceability is per origin, not global |
| Sourcing ban (manual + automatic on decline) | 4 | Operationally essential, not a nicety |
| Multi-parcel order detail, per-consignment invoices and returns | 4 | Frontend must assume N parcels |

### The one piece that cannot be deferred alongside sourcing

**Store order acceptance must ship in the same release as store sourcing.** The
moment store stock becomes sourceable, every stock-accuracy error becomes a
customer-visible cancellation. Accept/reject with a deadline, automatic
re-sourcing on decline, and the timed sourcing ban are not a later refinement —
they are what makes store sourcing safe to switch on at all. SAP bundles them for
this reason (`defaultTimedBanDeclineStrategy`), and splitting them across releases
would mean deliberately shipping the failure mode first.

There must also be *some* interface for store staff — even minimal: see incoming
orders, confirm the item is physically present, mark it handed to the courier.
Store staff do not operate shipping, but they cannot be silent participants in it
either. Scope this as a small focused screen, not a fulfilment suite.

### Settled

| Question | Answer |
|---|---|
| Do stores hold stock and dispatch? | Yes — stores are sourcing and dispatch origins; a courier collects |
| Store-first or DC-first? | **DC-first**, as an ordered tier, tunable once decline rates exist |
| Courier serviceability | **Location-specific** — modelled per lane (origin × destination) |

### Still to confirm

**How much buffer sits between online and walk-in demand?** Store stock is
sellable online while a walk-in customer can take the last unit at any moment.
`safety_stock` on `stock_level` handles the mechanism; the number is a
merchandising decision, and it can start conservative and tighten. Too low
produces declines and cancellations; too high hides sellable stock from the
website. This does not block Wave 2 — the column exists and defaults to zero.

### Wave 2 schema additions arising from this document

Consolidated, so the next build step is unambiguous:

```
market(code, currency, default_locale, tax_regime, active)
store.market_code            → market(code)
store.legal_entity_id        → legal_entity(id)

legal_entity(id, code, legal_name, pan, registered_address, settlement_account_ref)
gst_registration(id, legal_entity_id, state_code, gstin, invoice_series_prefix)

warehouse.type               -- DC | RETAIL_STORE | PARTNER
warehouse.state_code
warehouse.gst_registration_id → gst_registration(id)
warehouse.latitude, longitude
warehouse.priority, score
warehouse.fulfils_delivery, fulfils_pickup
warehouse.sourcing_enabled

retail_store(warehouse_id → warehouse(id), display_name, address_id,
             opening_schedule, pickup_enabled, phone)

store_warehouse(store_id, warehouse_id)

consignment(id, order_id, warehouse_id, gst_registration_id,
            status, courier_id, awb, dispatched_at, ...)
consignment_entry(id, consignment_id, order_entry_id, quantity)

outbox_event(id, aggregate_type, aggregate_id, event_type, payload,
             created_at, processed_at, attempts, next_attempt_at)
```

Courier and serviceability tables (`courier_partner`,
`courier_pickup_location`, `courier_serviceability`,
`origin_destination_serviceability`) belong to Wave 3, alongside checkout — they
are not needed until a real delivery promise is shown.
