# Price Cache Strategy

No resolved-price cache is enabled yet. This is intentional: a cache keyed only
by SKU would leak contract prices and an incomplete key is worse than no cache.

When measurements justify caching, the key must include at least SKU, Store,
WebsiteMarket, Market, currency, customer type, customer groups, organization,
contract, quantity tier and a price-data version/effective-time bucket. Shared
B2C and private B2B caches must be distinct.

Writes must publish invalidation after Price Entry/List, contract, FX publication
or lifecycle changes. A bounded TTL is only a safety net. Search projections are
already a separate derived B2C read model and should not be confused with a
transactional price cache.

