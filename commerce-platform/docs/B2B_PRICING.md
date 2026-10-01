# B2B Pricing

Customer-specific pricing is **derived**, not stored per customer and SKU.

```
shared market Price Entry
      +  customer / organization / contract context
      +  reusable Price Rules
      +  quantity tiers
      +  sparse explicit Price Overrides
      ↓
   PricingService
      ↓
   ResolvedPrice
```

## Why this shape

A million customers against a hundred thousand SKUs is a hundred billion
combinations. The commercial facts behind them are tiny: "ACME gets 25% off
shirts" is one row whatever the category holds, and it is still correct for the
shirt launched tomorrow. The previous model expressed the same agreement as one
Price Entry per SKU, which meant the catalogue and the contract had to be
re-reconciled on every product launch — and silently disagreed in between.

`PRICE_ENTRY` is now only ever a **shared** price: USA retail $59, India retail
₹3,499. Thousands of customers read the same row.

## The pieces

| Concept | Table | Holds |
|---|---|---|
| Shared/base price | `price_list` + `price_row` | What a thing costs in a place, in a currency |
| Reusable adjustment | `price_rule` | Whose deal it is, what it applies to, what it does |
| Quantity band | `price_rule_tier` | 1–49 / 50–99 / 100+, per rule, not per SKU |
| Negotiated exception | `price_override` | One party, one SKU, one agreed amount |

`price_list` carries **no** customer dimension. V60 removed `customer_type`,
`customer_group_id`, `organization_id` and `contract_id`; a "B2B market price"
is a `CUSTOMER_GROUP` rule over a `STANDARD_B2B` segment.

## Scopes

Narrowest first. Declared once, in `RuleScopeType`, which is also what
`specificity()` reads — the list and the ranking cannot drift apart.

```
CUSTOMER > CONTRACT > ORGANIZATION > ORGANIZATION_GROUP
         > CUSTOMER_GROUP > MARKET > GLOBAL
```

`ORGANIZATION_GROUP` is **not** a new table. `organization` already has
`parent_id` and a materialized path, so a group is an ancestor organization and
an existing customer's membership needs no new data. `CUSTOMER_GROUP` reuses
`customer_segment`.

## Targets

```
SKU > PRODUCT > PRODUCT_GROUP > COLLECTION > BRAND > CATEGORY > ALL_PRODUCTS
```

Every one of these already existed in the catalogue. `price_group` was widened
to many-to-many (`product_price_group`) so a product can be in
`SUMMER_COLLECTION` and `CLEARANCE` at once; `product.price_group_id` remains
the primary group and is seeded into it.

Category targeting is **transitive**: a rule on SHIRTS reaches products filed
only under FORMAL-SHIRTS. `ProductTargetingDirectory` resolves the ancestor set
in one recursive query, so the walk lives in one place rather than in every
consumer. Categories are a DAG here, so this is a reachable set, not a path.

## Adjustments

Typed, never a formula string — a string is unreviewable by the merchandiser
approving it, unindexable by the query looking for competing rules, and unsafe
to evaluate on imported input.

`PERCENT_DISCOUNT`, `FIXED_DISCOUNT`, `PERCENT_MARKUP`, `FIXED_MARKUP`,
`FIXED_PRICE`, `PRICE_FACTOR`.

Direction is carried by the **type**, never the sign of the value, so a stored
`-20` is a detectable error rather than a markup. Monetary types require a
currency; percentages and factors are dimensionless.

## Resolution

1. Resolve the commerce context (store / website-market / market / currency).
2. Resolve the customer context — organization, ancestors, segments, active
   contract. All server-derived; see "Trust" below.
3. Resolve the shared base price from `price_list` / `price_row`.
4. Load rules whose **scope** names this buyer (one query, scope-filtered in SQL).
5. Filter by product target, currency, commerce scope and validity.
6. Resolve the quantity tier — at most one can match, because the database
   enforces non-overlapping bands.
7. Rank by specificity, then priority, then code.
8. Apply per the winner's stacking policy.
9. Check for a negotiated override — it outranks everything and needs no base.
10. Round, if anything was computed.

Commercial endings take the **nearer** ending, not the one above: a computed
100.00 becomes 99.99, not 100.99. Rounding away from the round number inverts
the only reason to end a price in .99. Ties go to the lower ending, matching how
the resolver settles equal-specificity prices — in the shopper's favour.

A published market price is **never** rounded. It was chosen by a merchant, not
derived, and running a rounding rule over it would quietly restate it.

## Rules do not compound by default

```
USA retail        100
generic B2B       -10%
GOLD              -20%
ACME contract     -25%
```

The answer is **80** — the narrowest scope wins outright — not
`100 × 0.90 × 0.80 × 0.75 = 54`. Each of those was negotiated as *the* price,
not as a layer. `StackingPolicy` makes any other behaviour an explicit choice:
`EXCLUSIVE` (default), `BEST_PRICE`, `STACKABLE`, `STACKABLE_WITHIN_GROUP`,
`FIRST_MATCH`.

Ranking is a total order: specificity, then priority, then code. The code
tie-break exists so that two equally specific rules are not separated by
whatever order the database returned them in — a customer's price must not
change because an unrelated row was inserted.

## Overrides stay sparse

If ACME may buy 50,000 SKUs and negotiated 30 of them, there are **30** rows.
Anything expressible as a category, a brand, a collection or the whole
catalogue belongs in a rule. An override carries `NO_PROMOTIONS`: a price two
parties agreed on is the whole deal, and letting a cart voucher stack on it
discounts the contract twice.

Rules and overrides are separate endpoints (`/admin/v1/price-rules`,
`/admin/v1/price-overrides`) rather than one flagged resource. A merchandiser
posting to the second in a loop is expressing something that should have been a
rule, and two URLs make that visible in an access log.

## Trust (§43)

`customerId`, `organizationId`, `contractId` and `customerGroupIds` decide what
someone pays. Every one is read by the backend from the authenticated customer;
no endpoint accepts them as input. `PricingContextFactory` is the single
implementation — the cart, the product page, the market switcher and search all
call it, so the price shown is resolved by the rules that will charge it.

Scope is enforced **twice**, independently: the repository query filters by
scope in SQL, and `PricingContext.matchesScope` filters again in Java. Each has
been verified sufficient on its own; a cross-buyer leak requires both to fail.

## Quantity tiers

Inclusive at both ends, as a merchandiser writes them. Non-overlap is a database
guarantee — a GiST exclusion constraint over `int8range` — not only a service
check, so an import cannot bypass it. `int8range` with a NULL upper bound rather
than `int4range` with a sentinel: an inclusive int4 upper of 2147483647
normalises to an exclusive 2147483648 and overflows, which made `100+` — the
commonest band there is — impossible to save.

The service-layer check remains, because the constraint is the guarantee and the
service is the error message. A merchandiser should be told which two bands
collide, not shown a constraint violation.

## Provenance

`ResolvedPrice` carries `basePrice` and the ordered `adjustments` that produced
the selling price, each naming its rule or override, its tier, and the running
amount. A derived price cannot be explained by opening a row, and "why does ACME
pay 42?" is asked by disputed invoices, margin reports and support calls alike.

## Concurrency

Every pricing write is version-checked: price lists, rules, overrides, and —
since V62's companion change — price entries on both reprice and withdraw. The
version must come from a row the operator actually loaded; the Backoffice
refuses to write a row that is not on screen rather than fetching a version to
satisfy its own check, which would make the check vacuous.

A cart line's promotion policy is persisted rather than derived
(`cart_entry.promotion_policy`, V62). It was in-memory only, which made
promotion suppression depend on pricing having run earlier in the same pass —
an ordering nothing enforced. A reload can no longer downgrade a negotiated
line to ALLOW_PROMOTIONS and let a voucher discount a contract twice.

## Audit

Every contextual pricing write goes through `PriceOperationsService`, which
records it to `staff_audit` in the same transaction — price lists, entries, FX
rates and generation, rounding rules, and the rules and overrides themselves.
A status change or edit carries the previous value, because the question asked
later is not "was this edited" but "what was it before".

The original price-row surface (pricing a variant or style, repricing,
withdrawing, bulk import) has been audited by `MerchandisingService` since it
was written and stays there; the two façades do not overlap, so one act never
produces two rows.

V56's separate `price_audit` table was never written to and V61 drops it.
`staff_audit.detail` is JSONB and carries everything it offered, and it is the
table the Backoffice audit viewer already reads. Two trails would mean two
answers, and the older one would be the one nobody checked.

## Backoffice

Two screens under Base Commerce: **Pricing rules** and **Negotiated prices**.
The rules screen restates the reach of what you are about to save in plain
English before you save it, because one mistyped scope reaches a whole
catalogue. The negotiated-prices screen warns once a single party accumulates
enough per-SKU rows to look like the matrix this model exists to avoid.

## Still open

- Search projections remain anonymous B2C only. Exact B2B sorting and faceting
  across a whole result set is not implemented; personalized pricing is overlaid
  after candidate discovery.
- `SELECTED_PROMOTIONS_ONLY` fails closed until promotion allow-lists exist.
- No resolved-price cache. See [PRICE_CACHE_STRATEGY.md](PRICE_CACHE_STRATEGY.md):
  an incomplete cache key leaks contract prices, and that is worse than no cache.
- No Backoffice screen for product pricing groups; `PRODUCT_GROUP` rule targets
  are entered by id.
