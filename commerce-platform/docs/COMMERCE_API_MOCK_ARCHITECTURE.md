# Commerce API Mock Architecture

Design for `commerceapimocks` — a standalone Spring Boot application that stands in
for every external API this platform calls, so lower environments can exercise the
real integration code without touching a real provider.

**Status: design only. No production code has been changed by this analysis.**

Companion documents: `OUTBOUND_API_AUDIT.md` (what actually integrates outward
today), `MOCK_API_INVENTORY.md` (endpoint-by-endpoint contracts),
`EXTERNAL_API_CONFIGURATION.md` (how switching works),
`RESILIENCE_TESTING.md` (how to prove the resilience layer behaves).

## 1. The one rule this design is built around

The domain layer must never know whether it is talking to a real provider or the
mock. There is no `if (mock)` anywhere, and no second implementation class selected
at wiring time.

```
OrderService / PaymentService / ConsignmentDispatchService
        │  (domain — knows nothing about transport)
        ▼
PaymentGateway / FulfilmentDispatcher / NotificationSender     ← the port
        │
        ▼
RazorpayGateway / ThirdPartyLogisticsDispatcher / ...          ← the adapter
        │  one implementation, used in every environment
        ▼
Resilience4j  (circuit breaker → retry → time limiter)
        │
        ▼
ExternalEndpointResolver          ← the only place the switch lives
        │
        ├── MOCK ──► http://localhost:9090/mock/...   (commerceapimocks)
        └── REAL ──► https://api.razorpay.com/v1      (provider)
```

The switch is a **URL**, resolved from configuration. That is the whole mechanism.
Because the adapter is identical in both modes, a lower environment exercises the
real HTTP call, the real auth headers, the real JSON parsing and the real error
branches — which is precisely what today's in-process `StubPaymentGateway` does
not.

### Why not conditional beans

The alternative — a `MockPaymentGateway` bean activated by a Spring profile — is
what the codebase does today for payments, and it has three costs:

1. The mock path and the real path run **different Java**. Every line of
   `RazorpayGateway` (auth, form encoding, `HttpStatusCodeException` handling) is
   unexercised in the environment where you have the most freedom to test it.
2. It puts environment awareness in the wiring, so "does this work against the real
   provider" is only answerable in production.
3. It multiplies: every new integration needs a second class and a second profile
   condition, and they drift.

Pointing a URL at a different host has none of these properties. **`StubPaymentGateway`
should be retired** once `commerceapimocks` serves the payment contracts.

## 2. Module structure

`commerceapimocks` becomes a Gradle subproject of the existing backend build,
producing its own `bootJar` and its own `main()`:

```
commerce-platform/
├── backend/
│   ├── settings.gradle.kts           ← add "commerceapimocks"
│   ├── app/ shared/ payment/ sales/ …
│   └── commerceapimocks/             ← NEW, depends on NOTHING in this build
│       ├── build.gradle.kts
│       └── src/main/
│           ├── java/com/fashion/commerceapimocks/
│           │   ├── CommerceApiMocksApplication.java
│           │   ├── controller/
│           │   │   ├── RazorpayMockController.java
│           │   │   ├── StripeMockController.java
│           │   │   ├── LogisticsMockController.java
│           │   │   ├── VendorMockController.java
│           │   │   └── NotificationMockController.java
│           │   ├── scenario/
│           │   │   ├── MockScenario.java
│           │   │   ├── MockScenarioResolver.java
│           │   │   └── MockResponseBuilder.java
│           │   ├── fixture/
│           │   │   └── MockFixtureLoader.java
│           │   ├── callback/
│           │   │   └── CallbackDispatcher.java      ← drives inbound webhooks
│           │   └── configuration/
│           │       └── MockProperties.java
│           └── resources/
│               ├── application.yml
│               └── mock-data/
│                   ├── payment/  logistics/  vendor/  notification/
├── docs/
└── docker-compose.yml                ← add the mocks service
```

**Why a subproject rather than a separate top-level build.** It reuses the version
catalog, toolchain and CI that already exist, and "independently runnable" is
already satisfied — `./gradlew :commerceapimocks:bootRun` starts its own server on
its own port. The isolation that matters is *dependency direction*, and that is
enforced better here than by directory placement: nothing in the platform may
depend on it, and `ModuleBoundaryTest` (ArchUnit) can assert exactly that. A
separate build would duplicate the toolchain for no additional guarantee.

Trade-off, stated plainly: a subproject shares the Gradle version and Spring Boot
BOM with the platform. If the mocks ever need to pin a different Spring version to
emulate a provider quirk, split it out then.

### Changes inside the platform

```
backend/3PIntegration/src/main/java/com/fashion/commerce/integration/endpoint/
├── ExternalEndpointResolver.java     ← resolves logical name → base URL
└── ExternalApiProperties.java        ← commerce.external-api.* binding

backend/3PIntegration/src/main/java/com/fashion/commerce/integration/resilience/
├── ResilienceConfiguration.java      ← breaker/retry/timelimiter registries
└── ResilientHttpExecutor.java        ← one place calls are wrapped
```

`shared` is the right home: every module already depends on it, and it holds no
business logic. Adapters stay where they are — `RazorpayGateway` remains in
`payment`, the dispatchers remain in `sales`. Only their **base URL** and their
**call wrapping** change.

## 3. External API abstraction strategy

Three of the five integrations already have a proper port. The work is to make the
remaining call sites uniform, not to invent new abstractions.

| Integration | Port today | Action |
|---|---|---|
| Razorpay / Stripe | `PaymentGateway` ✔ | resolve `base-url` through the resolver; wrap calls; retire `StubPaymentGateway` |
| 3PL / drop-ship vendor | `FulfilmentDispatcher` ✔ | resolve per-partner `endpoint_url` through the resolver; wrap calls |
| Notification | `NotificationSender` ✔ | add an `HttpNotificationSender` adapter; keep `LoggingNotificationSender` as the no-provider default |
| S3 | `StorageProvider` ✔ | no new adapter — point `endpoint-override` at LocalStack/MinIO |
| Malware scan | `MalwareScanner` ✔ | add an `HttpMalwareScanner` adapter (optional) |

Adapters keep their provider-specific shape. A "universal external client" that
normalises Razorpay and Stripe into one request type would have to invent a lowest
common denominator and would lose exactly the provider differences (`Idempotency-Key`,
form vs JSON encoding, `REVIEW` outcomes) the existing adapters model correctly.

## 4. Real-vs-mock configuration

One property block, one resolver. Full detail in `EXTERNAL_API_CONFIGURATION.md`.

```yaml
commerce:
  external-api:
    mode: ${EXTERNAL_API_MODE:REAL}        # REAL | MOCK — global default
    mock-base-url: ${MOCK_BASE_URL:http://localhost:9090/mock}
    providers:
      razorpay:  { mode: ${RAZORPAY_MODE:}, real-base-url: https://api.razorpay.com/v1, mock-path: /razorpay/v1 }
      stripe:    { mode: ${STRIPE_MODE:},   real-base-url: https://api.stripe.com/v1,   mock-path: /stripe/v1 }
      notification: { mode: ${NOTIFICATION_MODE:}, real-base-url: "", mock-path: /notification/v1 }
```

Resolution order for a provider: its own `mode` if set, else the global `mode`. So
one environment variable flips everything, and a single provider can still be
pinned to `REAL` to test one integration for real without also pointing payments at
a live gateway.

**Fulfilment partners are the exception, and deliberately so.** Their endpoint lives
in `fulfilment_partner.endpoint_url` — a database row, because one deployment uses
several 3PLs at once and an endpoint is per-partner, not per-environment. For these
the "switch" is already data: point a partner row at the mock. The resolver still
runs, so a `mock-base-url` override can redirect them wholesale in a sandbox, but
the row is the source of truth.

**Production safety.** `MOCK` is refused when a production profile is active — the
application fails to start rather than quietly transacting against a mock. See
§9.

## 5. Mock endpoint inventory

Summarised here; full request/response contracts in `MOCK_API_INVENTORY.md`.

| Provider | Mock path | Mirrors |
|---|---|---|
| Razorpay | `/mock/razorpay/v1/orders`, `/payments/{id}/capture`, `/payments/{id}/refund` | Razorpay Orders/Payments API |
| Stripe | `/mock/stripe/v1/payment_intents`, `/{id}/capture`, `/{id}/cancel`, `/refunds` | Stripe PaymentIntents/Refunds |
| 3PL | `/mock/logistics/v1/shipments`, `/shipments/prepare` | the contract `ThirdPartyLogisticsDispatcher` already speaks |
| Vendor | `/mock/vendor/v1/orders` | the contract `DropShipVendorDispatcher` already speaks |
| Notification | `/mock/notification/v1/messages` | a generic send-message provider |
| Control plane | `/mock/_control/scenarios`, `/_control/callbacks` | scenario override + callback triggering (not a provider API) |

The logistics and vendor contracts are **already defined and already exercised** by
`DispatchSimulatorController`; those two move across essentially unchanged.

## 6. Scenario / failure simulation

A mock that only returns success is a mock that proves nothing. Every endpoint
resolves a `MockScenario` before responding.

Resolution order, first match wins:

1. **Per-request header** — `X-Mock-Scenario: insufficient_funds`. Explicit, and
   what an automated test uses.
2. **Control-plane override** — `POST /mock/_control/scenarios` pins a scenario for
   a provider until cleared. For manual exploration in a shared environment.
3. **Deterministic input rule** — derived from the request, so a scenario is
   reproducible with no setup at all. This is the pattern the codebase already
   uses: `StubPaymentGateway` declines on an amount ending `.13`;
   `DispatchSimulatorController` refuses a postcode ending `99`.
4. **Default** — success.

Scenario kinds every provider supports:

| Scenario | Behaviour |
|---|---|
| `success` | canonical happy path from the fixture |
| `business_decline` | provider-shaped refusal (`insufficient_funds`, `out_of_stock`, `unserviceable_pincode`) — a 2xx or 4xx *with a valid body*, not a transport error |
| `http_4xx` / `http_5xx` | raw status, for the adapter's error branches |
| `slow` | fixed delay, configurable, for time-limiter tests |
| `timeout` | delay beyond any sane limit |
| `malformed` | valid HTTP, unparseable body |
| `flaky` | fails N times then succeeds — drives retry and breaker half-open |

Delays and the `flaky` failure count are configuration, not code, so a test can
tune them without a rebuild.

**Determinism is a hard requirement.** No randomness, no wall-clock branching.
A random mock makes the failure paths — the only ones worth testing — impossible to
reach on demand, and turns CI red intermittently for reasons nobody can reproduce.

**Idempotency must be honoured.** `Idempotency-Key` (Stripe) and the body's
`idempotencyKey` (fulfilment) replay the first outcome. A mock that ignores them
would let a double-charge bug pass every lower-environment test.

## 7. Callbacks: the mock has to be able to call back

Three of the five integrations are asynchronous — a payment is confirmed by
webhook, a parcel is reported shipped or delivered by the partner. A request/response
mock cannot drive those flows, so `commerceapimocks` owns a `CallbackDispatcher`
that posts to the platform:

- automatically, a configurable delay after the triggering request (a dispatched
  parcel reports `shipped` 5s later), or
- on demand, via `POST /mock/_control/callbacks` naming the callback and payload.

This is what makes `DELIVERED`, `PARTIAL` and `CANCEL` reachable in a lower
environment at all — today nothing can produce them without hand-written curl.

Razorpay callbacks are **HMAC-signed**; the mock must sign with the same
development secret the platform verifies with, or the signature check (which
correctly rejects unsigned calls with 401) makes the callback untestable.

## 8. Resilience4j architecture

Absent today — zero breakers, zero retries, timeouts only. Every outbound call gets
wrapped, in this order:

```
CircuitBreaker ( Retry ( TimeLimiter ( call ) ) )
```

Breaker outermost so that retries happen *inside* one logical attempt and a breaker
trip short-circuits before any retry is spent. Time limiter innermost so each
individual attempt is bounded, not the whole retry sequence.

### Instance keys — the part that is easy to get wrong

One breaker per **remote system**, not per integration type:

| Instance key | Covers |
|---|---|
| `payment-razorpay`, `payment-stripe` | one per gateway — Stripe failing must not stop Razorpay |
| `logistics-{partnerCode}` | **one per partner row** |
| `vendor-{partnerCode}` | **one per partner row** |
| `notification-{channel}` | email and SMS fail independently |

The fulfilment cases are the trap. Endpoints come from `fulfilment_partner` rows and
several partners run simultaneously; a single `logistics` breaker would let one
failing operator stop parcels going to a healthy one. Resilience4j supports this
through `CircuitBreakerRegistry.circuitBreaker(name, config)` with a name built at
call time.

### Policy per class of integration

| | Payments | Fulfilment | Notification | S3 |
|---|---|---|---|---|
| Connect / read timeout | 5s / 20s (unchanged) | 5s / 15s (unchanged) | 3s / 10s | SDK default |
| Time limiter | 25s | 20s | 12s | — |
| Retry attempts | **1 (none)** for authorize/capture; 3 for read-only | 3 | 3 | SDK's own |
| Retry backoff | exponential, 200ms base, jitter | exponential, 500ms base, jitter | exponential | — |
| Retry only on | connect failure, 5xx, timeout | same | same | — |
| Breaker window | 20 calls sliding | 20 calls | 20 calls | — |
| Failure-rate threshold | 50% | 50% | 60% | — |
| Open duration | 30s | 60s | 30s | — |
| Fallback | fail the request | fail the dispatch | queue via outbox | — |

**Money-moving calls are not retried on an ambiguous outcome.** A timeout on
`capture` means the provider may have captured; retrying risks a double charge.
Razorpay's adapter is idempotent only where the provider makes it so, and Stripe's
`Idempotency-Key` is what *earns* it a retry — Razorpay's capture, which carries no
such key today, must not get one. This is a deliberate asymmetry, not an oversight.

**Notification failures fall back to the outbox** rather than failing the caller:
the outbox already retries with backoff, and an order must not fail because a
confirmation email bounced.

## 9. Security considerations

1. **The mock must be unreachable from production.** `ExternalApiProperties`
   validates on startup: `mode=MOCK` while the `prod` profile is active is a fatal
   error, not a warning. This mirrors how `UserProperties` already refuses the
   checked-in JWT secret.
2. **No real credentials, ever.** The mock accepts any auth header and never
   validates a secret, so there is nothing for a leak to expose. It must never be
   given a real key "so it behaves realistically".
3. **Extracting the simulator improves production posture.**
   `DispatchSimulatorController` is currently in the production application behind
   `permitAll`. Moving it out deletes that surface entirely.
4. **The control plane is a write API.** `/_control/**` changes behaviour for every
   caller of a shared environment, and can trigger callbacks *into* the platform.
   Bind the mock to a private network, and require a shared token on `/_control/**`.
5. **The mock is not a security oracle.** It must not be used to test signature
   verification passing — only that the platform rejects bad signatures. Signing
   development callbacks with a development secret is fine; treating a green mock
   run as evidence the real HMAC works is not.
6. **Fixtures are synthetic.** No production payloads, no real PAN/UPI/card values,
   no real customer data — a mock fixture directory is the easiest place for real
   data to end up in version control by accident.

## 10. Test strategy

| Level | Where | What it proves |
|---|---|---|
| Adapter unit | existing module tests, `MockRestServiceServer` | what each adapter does with a provider's answer, including answers a healthy mock never gives (500, malformed, timeout). **Already exists** for the dispatchers — `FulfilmentDispatcherTest` is the template. |
| Mock contract | `commerceapimocks` tests | each mock endpoint returns the documented shape and honours scenario selection and idempotency |
| Resilience | platform tests against the mock's `flaky`/`slow`/`timeout` scenarios | retry counts, breaker opens and recovers, fallback fires. See `RESILIENCE_TESTING.md`. |
| Integration | platform IT with `mode=MOCK` | the adapter, resilience layer and resolver work end to end over real HTTP |
| Contract drift | a pinned fixture per provider | the mock still matches the provider's documented schema |

**The mock does not replace the adapter unit tests.** A healthy mock cannot produce
a connection reset or a truncated body; `MockRestServiceServer` can. Both layers are
needed, and the existing tests already cover the harder half.

## 11. Implementation phases

Each phase is independently shippable and leaves the platform working.

**Phase 1 — Resilience, no mocks yet.** Add Resilience4j to the version catalog,
`ResilienceConfiguration` and `ResilientHttpExecutor` in `shared`, and wrap the five
existing outbound calls. Highest value on its own: it closes the "a transient 502
fails a checkout" gap that exists today, and it is independent of the mock server.

**Phase 2 — The resolver.** `ExternalApiProperties` + `ExternalEndpointResolver`,
with every provider defaulting to `REAL`. Behaviour-neutral by construction.

**Phase 3 — `commerceapimocks` skeleton + the fulfilment mocks.** Stand up the
module, move `DispatchSimulatorController` into it as
`LogisticsMockController`/`VendorMockController`, delete it from the platform, and
repoint the dev `fulfilment_partner` rows. Lowest-risk migration because the
contract already exists and is already exercised over HTTP.

**Phase 4 — Payment mocks, and retire the stub.** Razorpay and Stripe mock
controllers, scenario engine, fixtures. Switch lower environments to
`mode=MOCK` and delete `StubPaymentGateway`, so `RazorpayGateway` itself runs
everywhere.

**Phase 5 — Callbacks.** `CallbackDispatcher`, HMAC signing for payment webhooks,
the `/_control/callbacks` trigger. Makes `DELIVERED`, `PARTIAL`, `CANCEL` and
payment-authorised reachable without hand-written curl.

**Phase 6 — Notification.** `HttpNotificationSender` adapter plus the mock, with
the outbox fallback. The first integration where the mock *precedes* the real
provider, which is the seam's whole point.

**Phase 7 — Optional hardening.** Malware-scan mock, S3 failure scenarios beyond
what LocalStack gives, `docker-compose` wiring, contract-drift fixtures.

## 12. Deliberately out of scope

- **Mocks for integrations that do not exist** (tax determination, address
  validation, fraud, ERP, CRM, marketplaces, currency). Writing a mock first means
  inventing a contract nobody has agreed; it will be wrong in a way nothing detects.
  Add each when its real client is written.
- **Re-implementing S3.** `endpoint-override` plus LocalStack is strictly better
  than a hand-written S3 protocol emulation.
- **Replacing the adapter unit tests.** See §10.
- **Recording/replaying real provider traffic.** It puts real payloads in the repo,
  which §9.6 rules out.
