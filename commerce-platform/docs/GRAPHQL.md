# Storefront GraphQL API

`POST /graphql` serves the storefront and AI shopping agents. It sits beside the
REST storefront API (`/storefront/v1`) and calls the same services, so a price,
a stock figure or a cart rule is always the same whichever API asked.

Schema: `backend/app/src/main/resources/graphql/schema.graphqls`. Every type and
operation carries a description, so an agent learns what it can do by
introspection alone.

## Where it sits

```
 Web (Angular SSR)   Mobile   AI agents   Spartacus/OCC clients
        │              │          │               │
        └──────────────┴────┬─────┴───────────────┘
                            ▼
                API gateway (planned: AWS API Gateway, or Azure API Management)
                auth at the edge, rate limits, routing, API keys per channel
                            │
                            ▼
   ┌─────────────────── commerce platform (Spring Boot) ───────────────────┐
   │ Channel layer (the BFF): /graphql · /storefront/v1 · /occ/v2 · /admin  │
   │   aggregates calls, shapes payloads per page, holds channel concerns   │
   │ Core bounded contexts: catalog, pricing, inventory, cart, order, CMS…  │
   │   channel-neutral; module boundaries enforced by ArchUnit tests        │
   └────────────────────────────────────────────────────────────────────────┘
```

The channel layer plays the backend-for-frontend role: one `product` query
composes catalog, pricing, inventory, media, reviews and navigation into one
response, while the core modules know nothing about pages or channels. It runs
inside the same deployable rather than as a separate service, which keeps
deployment simple today; it can be split out later without touching the core,
because it only depends on the modules' public `api` packages.

The API gateway is infrastructure and is not in this repository. Until one is in
front, the platform's own guards apply: JWT validation, the per-client rate
limiter (which only trusts `X-Forwarded-For` from configured proxies) and the
GraphQL query limits below.

## Calling it

Send the same context headers as the REST API:

| Header | Meaning |
|---|---|
| `X-Store` | Store code, for example `IN-WEB` (apparel) or `IN-ELEC` (electronics). Required. |
| `X-Market`, `X-Currency`, `X-Language`, `X-Country` | Optional market context; prices follow it. |
| `Authorization: Bearer <token>` | Only for a signed-in shopper. |

```bash
curl -s localhost:8080/graphql -H 'X-Store: IN-WEB' -H 'Content-Type: application/json' \
  -d '{"query":"{ product(code: \"KURTA-CHIK-001\") { product { name } price { from to currency } variants { id sku inStock options { name value } } } }"}'
```

### Operations

| Operation | Kind | Purpose |
|---|---|---|
| `product(code, variantId)` | query | Everything a product page shows, including SKUs with live stock |
| `categoryProducts(category, sort, page, size)` | query | Listing tiles for a category |
| `search(text, category, priceMin, priceMax, inStockOnly, sort, page, size)` | query | Free-text search with filters and facets |
| `cart(id)` | query | A cart and its server-calculated totals |
| `createCart` | mutation | Start an empty cart; the returned id is its key |
| `addToCart`, `updateCartQuantity`, `removeFromCart` | mutation | Change cart lines |

### A typical agent flow

1. `search(text: "silk saree", priceMax: 5000, inStockOnly: true)` to shortlist.
2. `product(code: …)` to read sizes, stock and the exact price of a SKU.
3. `createCart`, then `addToCart(cartId, variantId, quantity)`.
4. Hand the cart to the shopper, who completes checkout in the storefront.

## Rules

- **No checkout or payment over GraphQL.** An agent can fill a cart but cannot
  place an order or move money; a person completes checkout. This is the
  human-in-the-loop rule from the agentic commerce design.
- **Cart ownership is the same as REST.** A guest cart is reached by its id; a
  signed-in customer's cart only with that customer's token; every cart only in
  the store it was created in. Refusals are `NOT_FOUND`, so a guessed id reveals
  nothing.
- **Bounded queries.** At most 10 levels deep and 300 fields per query, and at
  most 48 items per page.
- **Errors.** Business errors come back with a GraphQL classification
  (`NOT_FOUND`, `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`) and the same
  `extensions.code` a REST problem response carries.

Tests: `StorefrontGraphQlIT` covers a product query, an unknown product, the
cart flow, cart ownership and the absence of any checkout mutation.
