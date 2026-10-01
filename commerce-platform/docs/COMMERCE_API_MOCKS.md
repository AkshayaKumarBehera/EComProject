# commerceapimocks

A standalone Spring Boot application that stands in for every external API the
commerce platform calls, so a lower environment can exercise the **real
integration code** without touching a real provider.

## Why it is a separate server

The platform switches between real and mock by resolving a different **URL**, not
by swapping a bean. That means the same adapter — the same auth headers, the same
form encoding, the same JSON parsing, the same error branches — runs in every
environment. A mock selected by profile would leave all of that untested exactly
where there is most freedom to test it.

```
OrderService / PaymentService        ← knows nothing about transport
        ↓
PaymentGateway / FulfilmentDispatcher ← the port
        ↓
RazorpayGateway / ThirdPartyLogisticsDispatcher  ← one adapter, every environment
        ↓
ResilientHttpExecutor                ← breaker, retry, bulkhead
        ↓
ExternalApiEndpointResolver          ← the only place the switch lives
        ↓
   MOCK → localhost:9090/mock/…       REAL → https://api.razorpay.com/v1
```

## Running it

```bash
# from commerce-platform/backend
./gradlew :commerceapimocks:bootRun --args='--spring.profiles.active=local'
```

It is a Gradle subproject of the backend build but depends on **no** platform
module, and no platform module depends on it — the structural guarantee that
keeps a mock out of production.

For the local compose stack, `docker compose up --build` also starts
`commerceapimocks` on port `9090` under the `local` profile. The shared Dockerfile
selects the standalone boot module with `BOOT_MODULE=commerceapimocks`; it does
not bundle the mock into the Commerce Platform image.

| | |
|---|---|
| Default port | `9090` |
| Override | `COMMERCE_API_MOCKS_PORT` |
| Health | `GET /actuator/health` |
| Info | `GET /actuator/info` |
| Status | `GET /mock-api/status` |
| Scenarios | `GET /mock-api/scenarios` |
| OpenAPI | `GET /swagger-ui.html` |

```bash
curl localhost:9090/mock-api/status
# {"application":"commerceapimocks","status":"UP","version":"1.0.0","port":9090,
#  "requestScenarioOverrideAllowed":true}
```

## Profiles

| Profile | Scenario override | Delays | Intended for |
|---|---|---|---|
| *(none)* | **off** | none | the safe default |
| `local` | on | 120–250ms | a developer's machine |
| `test` | on | none (short timeouts) | automated tests |
| `dev` | on | 150–250ms | shared dev environment |
| `qa` | **off** | 200–300ms | reproducible QA runs |

`allow-request-scenario-override` is the security boundary of this server: with it
on, any caller can make a payment provider return 500 on demand. It is off unless
a profile opts in, and there is a test (`ScenarioOverrideDisabledIT`) that runs
with no profile specifically to catch that flag regressing.

## Endpoints

Every path mirrors what the platform's adapter already calls.

| Integration | Endpoint | Notes |
|---|---|---|
| Razorpay | `POST /mock/razorpay/v1/orders` | JSON; returns `status: created` — Razorpay authorises in the browser |
| | `POST /mock/razorpay/v1/payments/{id}/capture` | |
| | `POST /mock/razorpay/v1/payments/{id}/refund` | |
| Stripe | `POST /mock/stripe/v1/payment_intents` | **form-urlencoded**, as the real API takes |
| | `POST /mock/stripe/v1/payment_intents/{id}/capture` | |
| | `POST /mock/stripe/v1/payment_intents/{id}/cancel` | |
| | `POST /mock/stripe/v1/refunds` | honours `Idempotency-Key` as the deterministic seed |
| 3PL | `POST /mock/logistics/v1/shipments` | books **and** labels: carrier + AWB |
| | `POST /mock/logistics/v1/shipments/prepare` | stages only: deliberately **no** carrier/AWB |
| Vendor | `POST /mock/vendor/v1/orders` | acknowledges; tracking normally follows by callback |
| Notification | `POST /mock/notification/v1/messages` | contract is **proposed**, not transcribed — see below |
| Content (CMS) | `GET /mock/content/v1/pages/{slug}` | contract is **proposed**; answers 404 for any slug but `home`, and varies the page by `market` |

## Scenarios

`SUCCESS`, `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`,
`RATE_LIMITED`, `SERVER_ERROR`, `TIMEOUT`, `SLOW_RESPONSE`, `EMPTY_RESPONSE`.

Selection order, first match wins:

1. `X-Mock-Scenario` header — **only where the profile allows it**
2. `mock.integrations.<name>.scenario`
3. `mock.default-scenario`

```bash
curl -X POST localhost:9090/mock/razorpay/v1/orders \
  -H 'Content-Type: application/json' -H 'X-Mock-Scenario: SERVER_ERROR' \
  -d '{"amount":150000,"currency":"INR","receipt":"ORDER-1"}'
```

All HTTP failures share one body, and `RATE_LIMITED` also sends `Retry-After`:

```json
{ "timestamp": "...", "status": 500, "code": "MOCK_SERVER_ERROR",
  "message": "Simulated external service failure", "requestId": "..." }
```

Three delays, because they test different things:

| | Behaviour |
|---|---|
| `mock.response.delay-ms` | baseline latency on every call |
| `SLOW_RESPONSE` (`slow-ms`) | slow enough to trip a slow-call threshold — but it answers |
| `TIMEOUT` (`timeout-ms`) | longer than any client timeout, so the caller gives up first |

Global defaults are inherited by each integration. An integration may override
only the values it needs:

```yaml
mock:
  integrations:
    payment:
      enabled: true
      scenario: SUCCESS
      delay-ms: 0
      timeout-ms: 60000
```

Setting `enabled: false` returns `503 MOCK_INTEGRATION_DISABLED`; it never
silently falls through to a generic proxy or a real provider.

Each supplied profile (`local`, `dev`, `qa`, and `test`) declares switches for
payment, logistics, vendor, and notification explicitly. Change an integration's
profile-specific value to `false` to disable it only in that environment.

## Dummy data is deterministic

The same request always produces the same ids. A mock returning a fresh random id
each call cannot be asserted against, and makes a test that depends on a reference
— a capture following an authorize — impossible to write.

Ids derive from something stable in the request (a receipt, an idempotency key, a
consignment reference) rather than a counter, which would drift across restarts
and between parallel runs:

```
receipt=ORDER-1001 → order_MOCK-90975   (every time)
```

## Fixtures

Provider-shaped response templates live below `src/main/resources/mock-data/`.
Only predefined classpath fixtures can be loaded: clients cannot provide fixture
paths, and names containing traversal characters are rejected. Dynamic values are
JSON-escaped before a template is parsed, so a legitimate quote or newline in a
request value cannot corrupt the response body.

Some integrations also keep **input-driven business rules**, carried over from the
in-process simulator this replaces, so existing tests keep working:

| Rule | Effect |
|---|---|
| postcode ends `99` | 3PL: `unserviceable_pincode`; vendor: `out_of_stock` |
| postcode ends `01` | vendor labels immediately (tracking inline) |

Note these are **business refusals** — a `200` carrying `REJECTED` — which is a
different thing from the framework's HTTP failure scenarios. Both need to be
reachable, because adapters treat them differently.

## Adding a new mock

The framework is the point: a new integration is a data provider and a thin
controller. Nothing else.

```java
@Component
class TaxMockDataProvider implements MockDataProvider {
    @Override public String integration() { return "tax"; }
    public Map<String, Object> quote(Map<String, Object> request) {
        return Map.of("quoteId", deterministicId("TAX", String.valueOf(request.get("orderId"))),
                      "taxAmount", 1800);
    }
}

@RestController
class TaxMockController {
    // ... constructor ...
    @PostMapping("/mock/tax/v1/quotes")
    ResponseEntity<Object> quote(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor("tax", "quotes", request), () -> data.quote(body));
    }
}
```

Scenario selection, delay, failure shaping, correlation and logging all come from
`MockResponseBuilder`. The controller resolves nothing, decides nothing and
simulates nothing — which is why the fiftieth mock behaves exactly like the first.

Add `mock.integrations.tax` to `application.yml` and the corresponding
`external-apis.integrations.tax` on the platform side.

**Only add a mock for an integration that actually exists.** Writing one first
means inventing a contract nobody has agreed; it will be wrong in a way nothing
detects. `NotificationMockDataProvider` is the single exception here and is
marked as such — no provider is contracted, so its shape is a proposal.

## Security

- **No real credentials, ever.** The mock accepts any auth header and validates
  nothing, so there is nothing for a leak to expose. Never give it a real key "so
  it behaves realistically".
- **Never expose it publicly.** Bind it to a private network. With scenario
  override on, it is a remote control for your integrations' failure modes.
- **The platform refuses to start in `MOCK` mode under a production profile** —
  `DefaultExternalApiEndpointResolver` throws rather than warns, and it logs which
  integrations are mocked at every startup.
- **Nothing sensitive is logged**: the framework logs integration, operation,
  scenario, status, duration and correlation id — never bodies, headers or
  credentials.
- **No filesystem fixture overrides or outbound calls.** This process only
  serves packaged classpath data and never acts as an HTTP proxy.

## Tests

```bash
./gradlew :commerceapimocks:test
```

| Suite | Covers |
|---|---|
| `MockFrameworkIT` | status/scenarios/health, every provider's success shape, determinism, Stripe form encoding, prepare-without-carrier, business refusals, all seven HTTP failure scenarios, `Retry-After`, `EMPTY_RESPONSE`, `SLOW_RESPONSE` timing, correlation propagation and generation |
| `ScenarioOverrideDisabledIT` | runs with **no profile** to prove the override flag is off by default |
| `MockFixtureLoaderTest` | fixture rendering, escaping, missing fixtures, and traversal rejection |

Platform side: `ExternalApiEndpointResolverTest` proves switching is configuration
only — including that a production profile refuses to boot pointed at a mock.
`ExternalApiResilienceE2EIT` starts this module separately and proves the real
platform chain for success, server errors, timeouts/slow calls, circuit opening,
and recovery without retrying Razorpay's non-idempotent operations.
