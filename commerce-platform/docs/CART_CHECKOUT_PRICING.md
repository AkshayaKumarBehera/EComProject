# Cart and Checkout Pricing

The client adds SKU and quantity; it never supplies price. The centralized cart
calculation pipeline validates the SKU, resolves contextual price, calculates
tax, delivery and eligible promotions, and writes a mutable line snapshot with
Price List/Entry provenance.

Market/currency changes rerun the same pipeline. Explicit market prices win; an
old amount is never converted merely because the currency changed.

Checkout always recalculates before creating an Order. If an amount changed, it
returns HTTP 409 with `priceChanges`, `previousGrandTotal`,
`currentGrandTotal`, and `currency`. That particular transaction commits only
the refreshed Cart snapshot, allowing the shopper to review it; order,
reservation, payment and outbox work has not started.

On acceptance, OrderEntry copies list price, effective price, source, Price List
and Price Entry references and calculation time. Historical orders never call
today's PricingService.

