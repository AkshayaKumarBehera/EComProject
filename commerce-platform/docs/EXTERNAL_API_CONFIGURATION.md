# External API Configuration

How the platform decides, per provider, whether to call the real API or
`commerceapimocks` — without any branch in business code.

**Status: implemented.** `ExternalApiProperties` + `ExternalApiEndpointResolver`
live in the `3PIntegration` module (`integration/endpoint`), and the Razorpay, Stripe, 3PL and vendor adapters
all resolve their base URL through them. Switching is configuration only, proven
by `ExternalApiEndpointResolverTest`.

> The property names below differ in one way from the original sketch:
> integrations are nested under `external-apis.integrations.<name>` rather than
> directly under `external-apis`. Without that wrapper an integration named
> `default-mode` would be indistinguishable from the setting of the same name.

## 1. The mechanism

One property block, one resolver, one decision point:

```
adapter → ResilientHttpExecutor → ExternalEndpointResolver.baseUrlFor("razorpay") → URL
```

The adapter asks for a logical provider name and gets a base URL. It never learns
which mode produced it. Nothing else in the platform reads these properties.

## 2. Properties

> **Where the keys live now.** `default-mode` and each integration's `mode` are
> in `3p-integration.yml` (module `3PIntegration`), together with every
> integration's on/off switch; the `base-url`s stay in `application.yml`. The
> keys and environment variables are unchanged, so the snippet below still
> describes the effective configuration. See
> [THIRD_PARTY_INTEGRATIONS.md](THIRD_PARTY_INTEGRATIONS.md#switching-integrations-on-and-off).

```yaml
external-apis:
  # REAL by default, so a deployment that configures nothing talks to providers
  # rather than silently to a mock.
  default-mode: ${EXTERNAL_APIS_DEFAULT_MODE:REAL}
  integrations:
    razorpay:
      mode: ${EXTERNAL_APIS_RAZORPAY_MODE:}          # blank = inherit the default
      real:
        base-url: ${EXTERNAL_APIS_RAZORPAY_REAL_BASE_URL:https://api.razorpay.com/v1}
      mock:
        base-url: ${EXTERNAL_APIS_RAZORPAY_MOCK_BASE_URL:http://localhost:9090/mock/razorpay/v1}
    stripe:
      mode: ${EXTERNAL_APIS_STRIPE_MODE:}
      real:
        base-url: ${EXTERNAL_APIS_STRIPE_REAL_BASE_URL:https://api.stripe.com/v1}
      mock:
        base-url: ${EXTERNAL_APIS_STRIPE_MOCK_BASE_URL:http://localhost:9090/mock/stripe/v1}
    logistics:
      mode: ${EXTERNAL_APIS_LOGISTICS_MODE:}
      real:
        base-url: ""      # per-partner, from fulfilment_partner.endpoint_url
      mock:
        base-url: ${EXTERNAL_APIS_LOGISTICS_MOCK_BASE_URL:http://localhost:9090/mock/logistics/v1}
    vendor:
      mode: ${EXTERNAL_APIS_VENDOR_MODE:}
      real:
        base-url: ""      # per-partner, from fulfilment_partner.endpoint_url
      mock:
        base-url: ${EXTERNAL_APIS_VENDOR_MOCK_BASE_URL:http://localhost:9090/mock/vendor/v1}
    notification:
      mode: ${EXTERNAL_APIS_NOTIFICATION_MODE:}
      real:
        base-url: ${EXTERNAL_APIS_NOTIFICATION_REAL_BASE_URL:}
      mock:
        base-url: ${EXTERNAL_APIS_NOTIFICATION_MOCK_BASE_URL:http://localhost:9090/mock/notification/v1}
```

### Resolution order

For integration `i`:

1. `integrations.i.mode` if set
2. otherwise `default-mode`

Then:

- `REAL` → `integrations.i.real.base-url`
- `MOCK` → `integrations.i.mock.base-url`

A resolved mode with no base URL **throws at resolution** rather than sending a
request to `null/orders` and reading the resulting 404 as the provider rejecting
the payment.

### Environment variables

Spring's relaxed binding means every property has an environment-variable form:

```bash
EXTERNAL_APIS_DEFAULT_MODE=MOCK
EXTERNAL_APIS_RAZORPAY_MODE=REAL
EXTERNAL_APIS_RAZORPAY_REAL_BASE_URL=https://api.razorpay.com/v1
EXTERNAL_APIS_RAZORPAY_MOCK_BASE_URL=http://localhost:9090/mock/razorpay/v1
```

One variable (`EXTERNAL_API_MODE=MOCK`) flips everything. A single provider can be
pinned back to `REAL` to exercise one integration for real without also pointing
payments at a live gateway — which is the common case when validating one new
provider in a sandbox.

## 3. Fulfilment partners are data, not configuration

3PL and vendor endpoints live in `fulfilment_partner.endpoint_url`, because one
deployment uses several partners at once and an endpoint is **per partner**, not
per environment. This was a deliberate decision when that feature was built, and it
does not change here.

So for these two, the normal switch is a data change — point a partner row at the
mock:

```sql
UPDATE fulfilment_partner
   SET endpoint_url = 'http://localhost:9090/mock/logistics/v1'
 WHERE code = 'ACME-3PL';
```

or through the admin API that already exists:

```
PUT /admin/v1/fulfilment-partners/ACME-3PL
```

The resolver still participates: when `logistics.mode=MOCK`, it **overrides** the
row's host with `mock-base-url`, so a sandbox can redirect every partner at once
without editing rows. Precedence, highest first:

1. `providers.logistics.mode = MOCK` → mock, ignoring the row's host
2. otherwise the row's `endpoint_url` verbatim

That ordering matters: the safety switch has to be able to win, or a copied
production database would quietly send parcels to a real 3PL from a test box.

## 4. S3 is switched differently, on purpose

`media.storage.s3.endpoint-override` already exists for exactly this, and
`S3StorageProvider` already rebuilds its client when the value changes. Point it at
LocalStack or MinIO:

```yaml
media:
  storage:
    s3:
      endpoint-override: ${MEDIA_S3_ENDPOINT_OVERRIDE:http://localhost:4566}
```

`commerceapimocks` does **not** implement the S3 protocol. Re-implementing
multipart upload, signature v4 and range GETs in a Spring controller would be worse
than either real option, and the seam already exists.

## 5. Environment matrix

| Environment | `EXTERNAL_API_MODE` | Notes |
|---|---|---|
| Local dev | `MOCK` | mocks on `localhost:9090`, S3 → LocalStack |
| CI | `MOCK` | mocks started as a service container; deterministic scenarios only |
| QA / staging | `MOCK`, selectively `REAL` | e.g. `STRIPE_MODE=REAL` against Stripe's own test keys |
| Pre-production | `REAL` | provider sandboxes |
| Production | `REAL` | `MOCK` is refused at startup — see §6 |

## 6. Production safety

`ExternalApiProperties` validates on startup and **fails fast**:

1. `mode=MOCK` (global or any provider) while the `prod` profile is active → refuse
   to start. Not a warning. A platform that silently transacts against a mock in
   production is worse than one that does not boot.
2. `mode=MOCK` with a blank `mock-base-url` → refuse to start.
3. `mode=REAL` with a blank `real-base-url` for an **enabled** provider → refuse to
   start.
4. `mock-base-url` pointing at a non-loopback, non-private host → warn loudly; a
   mock on the public internet is somebody else's server.

This mirrors patterns the codebase already uses: `UserProperties` refuses the
checked-in JWT secret, the payment properties refuse a half-configured gateway, and
`DispatchSimulatorController` warns loudly at startup whenever the simulator is on.

## 7. Migrating the existing switches

Three ad-hoc switches exist today and fold into the resolver:

| Today | After |
|---|---|
| `commerce.payment.razorpay.base-url` | `commerce.external-api.providers.razorpay.real-base-url` |
| `commerce.payment.stripe.base-url` | `…providers.stripe.real-base-url` |
| `StubPaymentGateway` selected by bean presence | deleted — set `razorpay.mode=MOCK` instead |

Keep the old keys as deprecated aliases for one release so a deployment's existing
environment variables do not break on upgrade.

**Retiring `StubPaymentGateway` is the point of the exercise.** It is selected by
*bean presence*, so the mock path and the real path run different Java: none of
`RazorpayGateway`'s auth, encoding, parsing or error handling is exercised when the
stub is active. Switching a URL instead means the real adapter runs in every
environment.

## 8. `docker-compose`

```yaml
services:
  commerceapimocks:
    build: ./backend/commerceapimocks
    ports: ["9090:9090"]
    environment:
      COMMERCE_MOCKS_PORT: 9090

  commerce-platform:
    build: ./backend
    ports: ["8080:8080"]
    environment:
      EXTERNAL_API_MODE: MOCK
      MOCK_BASE_URL: http://commerceapimocks:9090/mock
      # The mock calls back into the platform, so it needs to reach it:
      PLATFORM_BASE_URL: http://commerce-platform:8080
    depends_on: [commerceapimocks, commerce-db]
```

Note the callback direction. The mock is not only a server — it posts webhooks back
to the platform (`COMMERCE_API_MOCK_ARCHITECTURE.md` §7), so both containers must be
able to reach each other.
