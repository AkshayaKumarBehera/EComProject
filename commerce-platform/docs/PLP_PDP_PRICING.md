# PLP and PDP Pricing

## PLP/search

Standard B2C discovery uses a WebsiteMarket/market/currency search projection
for price filtering and sorting. Reindexing uses `BulkPricingService`, not one
service call per tile. Live price composition remains authoritative when hits
are returned.

Shared projections never contain organization, contract or rule-derived prices:
the index is built with an anonymous B2C context, so a negotiated price cannot
reach a shopper who searched for it. Exact B2B
sorting/faceting across an entire result set is not implemented. Personalized
pricing after candidate discovery remains pending; the current search response
uses the B2C compatibility price-range path.

## PDP

The initial PDP uses the legacy market/currency style-range adapter, which does
not carry WebsiteMarket or organization scope. When a variant is selected,
the client sends only its id. The backend verifies that it belongs to the
requested product and resolves its exact price with `PricingService` using the
trusted request/customer context. The client clears the previous SKU price while
the new one loads and disables Add to Bag without an authoritative result.
