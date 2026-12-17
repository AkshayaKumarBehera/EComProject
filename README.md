# Kalā Commerce Platform

[![CI](https://github.com/AkshayaKumarBehera/EComProject/actions/workflows/ci.yml/badge.svg)](https://github.com/AkshayaKumarBehera/EComProject/actions/workflows/ci.yml)

**A headless, multi-store, multi-country commerce platform built for agentic commerce.** One engine serves a web storefront, a back office, mobile and AI shopping agents through REST and GraphQL APIs.

### Highlights

- **Multi-store, multi-market:** two live demo stores (apparel and electronics), each country with its own currency, prices, tax, shipping and payment methods; a new market is configuration, not code.
- **Headless and API-first:** storefront REST API, a GraphQL API for storefronts and AI agents, and an SAP Commerce OCC-compatible API for Spartacus clients.
- **Agent-ready:** agents can search, compare and build carts over GraphQL, while checkout and payment stay with the shopper (human in the loop).
- **Commerce depth:** price resolution with FX-generated market prices and B2B pricing, promotions, GST with place of supply, cash on delivery, CMS with local or third-party content, OpenSearch/Elasticsearch search.
- **Payments and events:** Razorpay and Stripe behind an append-only payment ledger with verified webhooks; transactional outbox publishing to AWS SNS/SQS.
- **Built to be trusted:** modular monolith of 20+ bounded contexts with boundaries enforced by ArchUnit; about 1,100 automated tests on real PostgreSQL via Testcontainers.

### Tech stack

Java 21 · Spring Boot 3 · Spring Security (JWT) · Spring for GraphQL · PostgreSQL 16 · Flyway · Resilience4j · AWS S3/SNS/SQS · Angular 22 (SSR) · TypeScript · React Native/Expo · Docker · GitHub Actions

---

A multi-store, multi-country commerce platform. Two stores run on it today:
**Kalā Apparel** (`IN-WEB`) and **Kalā Electronics** (`IN-ELEC`). Both ship from
India to customers in India and abroad, each country with its own currency,
prices, shipping and tax.

| Part | What it is | Local URL |
|---|---|---|
| `commerce-platform/backend` | Spring Boot 3.3 / Java 21 modular monolith, PostgreSQL 16, Flyway | http://localhost:8080 |
| `commerce-platform/storefront` | Angular 22 customer storefront | http://localhost:4200 |
| `commerce-platform/backoffice` | Angular 22 admin (Base Store, catalog, prices, orders) | http://localhost:4300/backoffice |
| `sql/` | Seed data, organised by store | — |
| `commerce-platform/docs/`, `docs/` | Design notes and architecture decisions | — |

`commerce-platform/mobile`, `pos` and `store-app` are reserved channels. Each
has only a README describing its intended scope.

## Running it locally

You need Docker, Java 21 and Node.

```bash
# 1. Database (and, optionally, the app) — see backend/docker-compose.yml
cd commerce-platform/backend
docker compose up -d postgres

# 2. Backend. Flyway migrates the schema on startup.
./gradlew :app:bootRun

# 3. Seed data, into a freshly migrated, empty database
cd ../../sql && ./run-seed.sh commerce

# 4. Storefront and Backoffice, each in its own terminal
cd commerce-platform/storefront && npm install && npm start
cd commerce-platform/backoffice && npm install && npm start
```

Both frontends proxy `/storefront`, `/admin`, `/account`, `/auth` and `/staff`
to the backend, so there's no CORS setup in development.

The seeds refuse to run against a database that already holds products: a
second run would duplicate rows. [`sql/README.md`](sql/README.md) explains the
layout, the run order and the known gaps. One gap matters on a fresh database:
the `IN-ELEC` store and the websites and markets are created in the Backoffice,
not by the seeds.

## Tests

```bash
cd commerce-platform/backend && ./gradlew test                    # needs Docker (Testcontainers)
cd commerce-platform/storefront && npx ng test --watch=false
cd commerce-platform/backoffice && npx ng test --watch=false
```

Backend integration tests run against a real PostgreSQL, not H2 or mocked
repositories. The search suites also run against real OpenSearch and
Elasticsearch nodes with `./gradlew :app:test -PsearchEngines`; these are left
out of the default build because each image is over a gigabyte. Module boundaries are enforced by ArchUnit (`ModuleBoundaryTest`):
a module may use only another module's `api` package.

## How the backend is organised

One Gradle module per business area: `catalog`, `pricing`, `tax`, `delivery`,
`inventory`, `sales` (cart, checkout, orders), `payment`, `user`, `store`,
`content`, `promotion`, `search`, `media` and others. `shared` holds what every
module needs (money, errors, security, request context, address and region
rules). `app` is the composition root: controllers, the Backoffice
(`/admin/v1/**`) façades, which audit every change, and the Flyway migrations
under `app/src/main/resources/db/migration`.

Every third-party integration lives in its own module, `3PIntegration`:
payment gateways, couriers and vendors, the headless CMS, S3, AWS events and
the search cluster. It implements ports that the business modules declare, and
nothing depends on it. Each can be switched on or off, and
pointed at the real provider or a mock, in one file,
[`3p-integration.yml`](commerce-platform/backend/3PIntegration/src/main/resources/3p-integration.yml).
See
[`commerce-platform/docs/THIRD_PARTY_INTEGRATIONS.md`](commerce-platform/docs/THIRD_PARTY_INTEGRATIONS.md).

## Search

Product search runs on PostgreSQL by default. Set
`COMMERCE_SEARCH_ENGINE=opensearch` or `elasticsearch` to serve it from a
cluster instead. The index is created and filled automatically, and the same
tests run against all three engines. A store's products are re-indexed
automatically when its websites, markets or currencies change. See
[`commerce-platform/docs/SEARCH_ENGINES.md`](commerce-platform/docs/SEARCH_ENGINES.md).

## Checkout options

Two store-level options, switched on per store in **Backoffice → Base Store → Configuration**:
**CAPTCHA check enabled** (a captcha before the sign-up one-time code, with the provider chosen
per deployment) and **Express checkout enabled** (a signed-in customer's default shipping and
billing addresses replace the address step). See
[`commerce-platform/docs/CAPTCHA_AND_EXPRESS_CHECKOUT.md`](commerce-platform/docs/CAPTCHA_AND_EXPRESS_CHECKOUT.md).

## Staff sign-in with Okta

Backoffice staff can sign in through Okta (OpenID Connect, authorization code with PKCE) as well as
with email and password, which always remains. Okta never creates operators: an administrator sets
them up first. Off by default. See
[`commerce-platform/docs/STAFF_SINGLE_SIGN_ON.md`](commerce-platform/docs/STAFF_SINGLE_SIGN_ON.md).

## Selling in several countries

A **store** sells through **websites**. Each website serves **markets** (India,
the US, Germany…), and each market serves one or more countries. A cart is
always for one country and one currency, chosen from the shop's country
selector. Prices, shipping, tax and payment are all decided for that country.

What can be configured per country, and where:

| Concern | Configured in | Notes |
|---|---|---|
| Prices | Backoffice → Price settings → Prices | INR is authored; other currencies are FX-derived. See `commerce-platform/docs/MULTI_COUNTRY_PRICING.md`. |
| Shipping methods and prices | Backoffice → Base Store → **Delivery Methods** | Per country: which methods are offered, and a price ladder in the local currency (e.g. €12.99, free from €130). A country with no ladder of its own uses the store-wide one for its currency. |
| Tax rates | Backoffice → Base Store → **Tax** | Per country and tax class. Platform rates apply unless the store sets its own. Countries with states or provinces take a rate per region (see below). |
| Cash on delivery | Backoffice → Base Store → **Configuration** | Offered only for delivery within the store's home country, paid in its home currency. Capped per store (₹5,000 apparel, ₹10,000 electronics). |

### Tax

- **Prices include tax.** Tax is extracted from the price, not added at
  checkout, so the total a customer sees doesn't change when the tax rate does.
- **Rates are stored as fractions** (0.18 for 18%). The Backoffice takes
  percentages and converts them.
- **India** uses GST by tax class, with the apparel ₹1,000 threshold. Orders
  are invoiced as intra-state or inter-state from the shipping warehouse.
- **Orders abroad** are invoiced as zero-rated `EXPORT` consignments. VAT/GST
  for the UK, Germany, France, Australia, Singapore and the UAE is seeded by
  `sql/_shared/tax/80-international-vat.sql`.
- **Countries with states or provinces** (US, Canada, Australia, UAE, Germany,
  India) can take a rate per state, picked from the `country_region` list in
  the Tax tab. Checkout taxes an order at the rate of the state it's delivered
  to. **US and Canadian sales tax isn't entered yet**: those orders are taxed
  at 0% until per-state and per-province rates are added, and the Tax tab says
  so.

### Addresses

An order's address must be in the cart's country. India keeps its format:
10-digit mobile, 6-digit PIN, GST state. Other countries are checked against
their own postcode and phone formats, and must give a state or province where
carriers need one (US, Canada, Australia, UAE). The same rules apply to the
customer address book, which accepts addresses in any country the shop
delivers to. The rules live in `shared/geo/AddressRules` and
`shared/geo/RegionDirectory`.

## Before going live

- **GSTINs:** the West Bengal and Karnataka GST numbers in the seeds are
  development placeholders.
- **Payments:** the seeded merchant account uses the `stub` gateway. Configure
  Razorpay (`commerce-platform/backend/RAZORPAY-SETUP.md`).
- **Shipping and caps:** shipping prices and the COD caps are starting figures.
- **US and Canada tax:** needs per-state and per-province rates.
- **JWT secret:** set `COMMERCE_JWT_SECRET` and the `DB_*` variables from a
  secret manager. Never use the checked-in defaults.

## Contributing

Work on a branch and open a pull request against `main`. Keep backend changes
inside module boundaries, and add a Flyway migration rather than editing an
applied one. If you add a seed file, also add it to `sql/run-seed.sh` in
dependency order.

## Related projects

These repositories together make up an agentic commerce suite: a commerce platform, storefronts, an SAP Commerce integration, and AI assistants that shop through governed APIs.

| Repository | What it is |
|---|---|
| [EComProject](https://github.com/AkshayaKumarBehera/EComProject) | Headless, multi-store, multi-country commerce platform (Spring Boot, Angular, PostgreSQL) with REST and GraphQL APIs |
| [sap-commerce-customisations](https://github.com/AkshayaKumarBehera/sap-commerce-customisations) | SAP Commerce 2211 extensions and an agentic storefront service over OCC |
| [akkicsb2c](https://github.com/AkshayaKumarBehera/akkicsb2c) | B2C Composable Storefront (Spartacus 2211) with an AI shopping assistant |
| [akkicsb2b](https://github.com/AkshayaKumarBehera/akkicsb2b) | B2B Composable Storefront (Spartacus 2211) with an AI buying assistant |
| [omniroute-mcp](https://github.com/AkshayaKumarBehera/omniroute-mcp) | TypeScript client, CLI and MCP server for the OmniRoute AI gateway |
| [akkiai-streamlit-chatbot](https://github.com/AkshayaKumarBehera/akkiai-streamlit-chatbot) | Multi-user Streamlit chatbot with persistent Postgres chat history |

## Author

**Akshaya Kumar Behera**, Full Stack and Enterprise Commerce Architect (Java, Angular, SAP Commerce). [GitHub profile](https://github.com/AkshayaKumarBehera)

## License

Released under the [MIT License](LICENSE). Copyright © 2026 Akshaya Kumar Behera.
You may use, copy, modify and distribute the code, as long as the copyright and licence notice are kept.
