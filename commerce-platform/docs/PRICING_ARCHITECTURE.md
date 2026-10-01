> **Superseded in part by V60.** Customer-specific pricing is rule-driven, not
> one Price Entry per customer and SKU. Read [B2B_PRICING.md](B2B_PRICING.md)
> for the current model; the sections below still describe shared market
> pricing, FX and rounding accurately.

# Pricing Architecture

## Ownership

`backend/pricing` owns commercial price selection. Catalog owns products and
SKUs; Store resolves `CommerceContext`; Promotion, Tax, Search and Sales consume
pricing but do not author competing price algorithms.

The authoritative path is:

```text
CommerceContext + authenticated customer/organization + SKU + quantity + time
  -> PricingContext + PriceRequest
  -> PricingService / BulkPricingService
  -> ContextualPrice
  -> Promotion composition
  -> Cart snapshot
  -> Checkout recalculation
  -> immutable OrderEntry snapshot
```

`price_list` holds scope, lifecycle, precedence and promotion policy.
`price_row` remains the deployed physical table and now acts as Price Entry.
This retained existing history and avoided a second price table/service.

## Trust boundaries

- Store/Website/WebsiteMarket/Market/currency are resolved by the request filter.
- Customer id comes from the signed token.
- Organization, groups and active contract are read server-side.
- Storefront requests never submit an authoritative amount, organization id or
  contract id.
- Admin writes are protected by granular authorities and optimistic versions.

## Read models

Search owns `search_price_projection`, a B2C WebsiteMarket/market/currency read
model. It is safe for shared discovery and is not used as transactional truth.
Personalized B2B pricing after candidate discovery is still pending. Contract
prices must not be put in a shared search document.
