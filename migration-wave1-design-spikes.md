# Wave-1 Design Spikes — Inventory & Returns
## Closing the two contexts the discovery phase never deep-dived

Executes action 1 of the [build roadmap](migration-phase9-10-build-roadmap.md) §10, and closes risks **R3 (inventory under-specified)** and **R4 (returns under-specified)**.

**Why these two, and why now:** every other bounded context was reverse-engineered from a working SAP implementation. These two were not — inventory was only ever touched glancingly through stock populators, and returns were identified as existing (`return-process.xml`) but never analysed. So unlike everywhere else in this programme, there is no source mechanism to mine: both have to be *designed*. Inventory gates Wave 1; returns interacts with the order status model in Wave 2, so it must be decided before that model sets.

Both spikes end in **decisions**, not options — with the deferral explicitly recorded so nobody re-litigates them mid-sprint.

---

# Spike A — Inventory

## A1. The question that actually matters

Not "how do we store stock levels" (that's a table), but: **at what moment does a unit stop being sellable to someone else, and what happens when two shoppers race for the last one?** Everything else in inventory is bookkeeping around that.

## A2. Decisions

| # | Question | Decision | Rationale |
|---|---|---|---|
| A-1 | **When is stock reserved?** | **At checkout initiation, not add-to-cart.** TTL 15 minutes, extended on checkout-step progress, released on abandonment or expiry. | Reserving at add-to-cart locks inventory behind abandoned carts — fatal during a flash sale where cart-abandonment is high and stock is thin. Reserving at payment only is too late: it produces failed orders *after* the customer has paid. Checkout-initiation is the industry norm for fashion and the right trade-off. |
| A-2 | **Oversell protection** | Optimistic locking on `stock_level.row_version` + conditional atomic decrement (`UPDATE … WHERE quantity_on_hand - quantity_reserved >= :qty`), retried on conflict. | Pessimistic row locks serialize the hot SKU — exactly the wrong behaviour in the flash-sale scenario this platform must survive. Conditional update is a single round-trip and is inherently correct under concurrency. |
| A-3 | **ATP model** | **Simple:** `available = on_hand − reserved − safety_stock`. No forward-projection, no incoming-supply ATP. | Projected ATP earns its keep with long lead times and backorders. Neither applies to v1 fashion. Deferring costs nothing — the formula lives in one service method. |
| A-4 | **Safety stock** | **Yes** — per SKU per warehouse, default 0. | One column, prevents overselling the final unit against reconciliation drift between the platform and the warehouse. Cheapest possible insurance. |
| A-5 | **Backorder / pre-order** | **No for v1.** Out of stock means not sellable. | Fashion sells what exists. Pre-order (drops, new-season) is a real future ask but pulls in supply dates, partial fulfilment, and customer comms — a wave of its own, not a Wave-1 column. |
| A-6 | **Multi-warehouse allocation** | Model supports N warehouses; **v1 sources from the store's highest-priority warehouse with stock.** Split shipment stays behind gate Q10. | `store_warehouse.priority` already exists. Single-source keeps Wave 2's consignment logic to one shipment per order — a large simplification for launch. |
| A-7 | **Store/omnichannel stock** | **No for v1.** Warehouse pool only. | Ship-from-store and BOPIS need store-level stock accuracy that a launch operation won't have. |
| A-8 | **Movement audit** | **Yes** — append-only `stock_movement` ledger. | Non-negotiable. Without a movement ledger, warehouse-vs-platform discrepancies are unresolvable, and reconciliation disputes are a certainty. Its absence is a bug you discover in month three with no way to reconstruct history. |
| A-9 | **Low-stock signals** | Derived at query time, not stored. | "Only 2 left" is a read-model concern. |
| A-10 | **Stock ingestion** | Kafka event or bulk file, applied as *movements* — never as absolute overwrites. | Absolute-set semantics silently destroy concurrent reservations. Deltas are safe; absolute counts are only permitted through an explicit, audited reconciliation operation. |

## A3. Reservation lifecycle

```mermaid
stateDiagram-v2
    [*] --> HELD: checkout initiated<br/>(atomic conditional decrement)
    HELD --> CONFIRMED: order placed
    HELD --> RELEASED: checkout abandoned /<br/>cart mutated
    HELD --> EXPIRED: TTL elapsed<br/>(sweeper job)
    CONFIRMED --> RELEASED: order cancelled<br/>before dispatch
    CONFIRMED --> [*]: dispatched<br/>(on_hand decremented)
    RELEASED --> [*]
    EXPIRED --> [*]
```

**Critical invariant:** `quantity_reserved` must always equal the sum of `HELD` + `CONFIRMED` reservations for that stock level. Make this an integration test that runs under concurrency, not a code comment — it is the single assertion that catches almost every inventory bug.

**Dispatch semantics:** `on_hand` decrements at *dispatch*, not at order placement, and the matching reservation closes in the same transaction. Decrementing at placement makes cancellation accounting ambiguous.

## A4. Schema impact

Two changes, both applied to the V1 DDL:
- `stock_level.safety_stock INT NOT NULL DEFAULT 0`
- new **`stock_movement`** append-only ledger (type, quantity delta, reference, actor, timestamp)

## A5. Deferred — recorded so it isn't re-argued

Pre-order/backorder · projected ATP · ship-from-store / BOPIS · split-shipment sourcing *(gate Q10)* · warehouse capacity and slotting · lot/serial tracking.

---

# Spike B — Returns

## B1. Why this is a first-class flow, not an edge case

Indian online fashion runs **25–40% return rates** — cash-on-delivery and size uncertainty both drive it. At that volume, returns are not an exception path: they are a second order-management pipeline carrying roughly a third of the volume of the first. Designing them as an afterthought is how platforms end up with unreconcilable refunds.

## B2. Decisions

| # | Question | Decision | Rationale |
|---|---|---|---|
| B-1 | **Return window** | Per-store, configurable; default 7 days from delivery. | Varies by brand and category; must be data, not code. Measured from *delivery*, not placement — the only defensible basis. |
| B-2 | **Granularity** | **Line-level with quantity.** Partial returns are the default case. | Multi-item fashion orders are usually partially returned (kept one size, returning the other). Order-level-only returns would be unusable. |
| B-3 | **Exchange** | **No for v1** — return + repurchase. | True exchange means atomic reservation of the replacement while the original is in transit. Significant complexity; the size-swap use case is served acceptably by refund + rebuy at launch. Flagged as the most likely first post-launch addition. |
| B-4 | **QC gate** | **Yes** — mandatory. `RECEIVED → QC_PASSED \| QC_FAILED`. | At these volumes, worn/swapped/damaged returns are a real fraud and loss vector. Refund must not be automatic on receipt. |
| B-5 | **Refund timing** | On `QC_PASSED`. No refund-on-dispatch at launch. | Refund-before-inspection is a loss channel. Revisit selectively for high-trust customer segments once there's behavioural data. |
| B-6 | **Refund destination** | Original payment method. COD → bank transfer, requiring captured account details. Store credit is **not** built in v1. | Regulatory expectation and customer default. COD is the wrinkle and needs its own UX. |
| B-7 | **Refund amount** | Proportional: line value + proportional share of order-level discounts − non-refundable charges. **Delivery cost refunded only on full-order return.** | This is where returns and promotions collide (see B4) and where money quietly leaks. |
| B-8 | **Promotion/coupon reversal** | Full return reverses `coupon_redemption` (restoring the customer's allowance). Partial return re-evaluates promotions against the retained lines. | Without this, a customer keeps a threshold discount whose qualifying items they returned — a direct, repeatable loss. |
| B-9 | **Stock restoration** | On `QC_PASSED`, via a `stock_movement` — into sellable stock or a quarantine warehouse per QC outcome. | Reuses Spike A's ledger; no separate mechanism. |
| B-10 | **Pickup logistics** | Reverse-carrier fields on `return_request`; no separate consignment entity for v1. | Returns are single-package; the full consignment model is unnecessary weight here. |
| B-11 | **Refund traceability** | `return_request` links to the `payment_transaction_entry` that performed the refund. | Otherwise reconciliation between returns and the payment ledger is guesswork. |

## B3. Return lifecycle

```mermaid
stateDiagram-v2
    [*] --> REQUESTED: customer initiates<br/>(within window)
    REQUESTED --> APPROVED: auto or agent
    REQUESTED --> REJECTED: outside window /<br/>ineligible
    APPROVED --> PICKUP_SCHEDULED: reverse pickup booked
    PICKUP_SCHEDULED --> IN_TRANSIT: collected
    IN_TRANSIT --> RECEIVED: arrived at warehouse
    RECEIVED --> QC_PASSED: inspection ok
    RECEIVED --> QC_FAILED: worn / wrong item / damaged
    QC_PASSED --> REFUNDED: refund issued +<br/>stock restored
    QC_FAILED --> [*]: returned to customer /<br/>written off
    REFUNDED --> [*]
    REQUESTED --> CANCELLED: customer withdraws
    APPROVED --> CANCELLED
    CANCELLED --> [*]
    REJECTED --> [*]
```

All ten states already exist in the delivered `return_request` CHECK constraint — the spike validates that enum rather than changing it.

## B4. The hard part: refund maths under promotions

This is the genuine complexity in returns, and it is **not** "line total minus tax".

Given an order where a threshold promotion ("₹500 off over ₹3,000") applied across three items and the customer returns one:

1. Recompute the order **as if** the returned lines had never been present.
2. Re-evaluate promotions against the retained lines — the threshold may no longer be met.
3. Refund = (original order total) − (recomputed retained total), floored at zero.
4. If a promotion no longer qualifies, its benefit is **withdrawn from the refund**, never clawed back from the customer.
5. Reverse coupon redemption only when *no* line remains that the coupon's promotion applied to.

The mechanism that makes this tractable is `promotion_consumed_entry` — because it records exactly which lines, quantities, and adjusted unit prices each promotion consumed, the re-evaluation has a precise starting point. This is the concrete payoff for having preserved SAP's consumed-entry model rather than simplifying it away.

**This logic requires its own regression suite** with golden-file assertions. It is the highest-risk correctness surface outside the rule interpreter itself.

## B5. Schema impact

- `store.return_window_days INT NOT NULL DEFAULT 7`
- `return_request`: reverse-carrier/tracking fields, `delivered_at` basis, QC outcome notes, refund-transaction link
- Restoration reuses `stock_movement` from Spike A

## B6. Deferred

Exchange · store credit / wallet refunds · partial-quantity QC (some units pass, some fail) · fraud scoring on serial returners · self-ship returns · return-to-store.

---

# Combined outcome

| Item | Result |
|---|---|
| Risk **R3** (inventory under-specified) | **Closed** — scope fixed, deferrals recorded, schema updated |
| Risk **R4** (returns under-specified) | **Closed** — lifecycle validated, refund maths specified |
| Wave-1 gate (inventory depth) | **Answered** — A-1…A-10 |
| Wave-2 dependency (returns ↔ order status) | **Answered** — return states are independent of order status; an order reaching `COMPLETED` does not block a return |
| Open gate remaining | **Q10** (split shipment) — unaffected by these spikes; still due at Wave-2 start |
| New tests mandated | Concurrent-reservation invariant (A3) · refund-under-promotion regression suite (B4) |
