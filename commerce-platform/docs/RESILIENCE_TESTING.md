# Resilience Testing

How to prove the Resilience4j layer actually behaves — and why the mock server is
necessary but not sufficient for it.

## 1. Status

**Phase 1 is implemented.** All five outbound integrations now run through
`ResilientHttpExecutor` (`3PIntegration`, `integration/resilience`), with circuit breaker, retry and
bulkhead policy in `application.yml` and nothing hardcoded in Java.

| | Status |
|---|---|
| Resilience layer over all 5 outbound calls | **done** |
| Per-remote-system breaker isolation | **done** |
| Non-idempotent calls never auto-retried | **done** |
| Business-specific fallbacks, never fake success | **done** |
| Metrics + structured logging | **done** |
| Unit-level scenario suite (15 tests) | **done** — `ResilientHttpExecutorTest` |
| Mock-server integration scenarios | **done** — `ExternalApiResilienceE2EIT` |

The end-to-end chain is now proven over real HTTP: `ExternalApiResilienceE2EIT`
starts `commerceapimocks` in its own Spring context on its own port and has the
platform's own `RazorpayGateway` call it — same adapter, same Basic auth header,
same JSON parsing, same error branches. The only difference from production is
the URL the resolver hands back.

### What Phase 1 actually changed

Before: outbound calls had socket timeouts and **no retry at all** — a transient
502 from Razorpay failed a customer's checkout outright, and a slow provider could
occupy every servlet thread.

After: transport failures retry with jittered exponential backoff where the
provider's contract makes that safe; a failing provider's breaker opens and sheds
load instead of queueing; a bulkhead caps how much of the request pool one provider
can hold; and every call emits a structured line and Micrometer metrics.

Timeouts moved out of Java into configuration
(`commerce.payment.razorpay.read-timeout`, `commerce.fulfilment.read-timeout`).

## 2. Where the tests live

| Suite | Module | Covers |
|---|---|---|
| `ResilientHttpExecutorTest` | `shared` | the decoration itself — success, failure, retry, non-idempotent, 4xx, breaker open/half-open/close, isolation, time limiter, bulkhead, never-fake-success, metrics |
| `FulfilmentDispatcherTest` | `sales` | each adapter's behaviour against real provider answers, now through a real executor |
| `ExternalApiResilienceE2EIT` | `app` | platform → Resilience4j → commerceapimocks over real HTTP |
| `MockFrameworkIT` | `commerceapimocks` | every mock scenario, determinism, correlation |

```bash
./gradlew :shared:test --tests '*ResilientHttpExecutorTest'
./gradlew :app:test    --tests '*ExternalApiResilienceE2EIT'
./gradlew :commerceapimocks:test
```

### The end-to-end suite

Scenarios are driven by the **amount**, not an `X-Mock-Scenario` header, because
a real adapter sends the provider's headers and not ours — the same convention
`StubPaymentGateway` already used:

| Amount ends | Mock scenario |
|---|---|
| `13` | declined (4xx) |
| `77` | `SERVER_ERROR` (500) |
| `99` | `SLOW_RESPONSE` |

| # | Asserts |
|---|---|
| 1 | SUCCESS over HTTP; breaker CLOSED; the adapter's real `REVIEW` mapping (Razorpay authorises in the browser) |
| 2 | SERVER_ERROR is `ERROR`, never a success |
| 3 | one 5xx is one breaker failure — Razorpay's calls are non-idempotent and are not retried |
| 4 | four failures OPEN the breaker; the next healthy call is short-circuited without leaving the JVM |
| 5 | HALF_OPEN after the wait duration, then CLOSED on success |
| 6 | SLOW_RESPONSE trips the client read timeout and records a failure |
| 7 | a 4xx decline is `DECLINE` and does **not** count toward opening the breaker |
| 8 | full recovery once the mock is healthy again, with no intervention |

Two things the suite had to work around, both artifacts of running both
applications in one JVM rather than problems with either:

- **The classpaths merge**, so the platform's Spring Security auto-configures the
  mock's context and answered `302` to a login page. The test excludes the
  security auto-configurations; `commerceapimocks` has no security dependency of
  its own and needs none when run for real.
- **Two `application.yml` files** are then on that shared classpath, so the mock's
  settings are passed as command-line arguments rather than left to whichever
  file Spring loads first. Note `SpringApplicationBuilder.properties()` is the
  *default* property source and loses to `application.yml` — the port has to be a
  command-line argument or the mock tries to bind its configured 9090.

## 3. Two layers, and why both are needed

| | Adapter unit tests | Mock-backed integration tests |
|---|---|---|
| Transport | `MockRestServiceServer` (no socket) | real HTTP to `commerceapimocks` |
| Proves | what the adapter does with an answer | that resilience, resolver and adapter compose |
| Can produce | connection reset, truncated body, arbitrary status, instant timeout | realistic provider shapes, latency, stateful flakiness |
| Speed | milliseconds | seconds |

**A healthy mock cannot produce a connection reset mid-body, and a unit test cannot
prove the breaker and the resolver compose.** Both layers stay.

`FulfilmentDispatcherTest` is the existing template for the first column — it
already covers `withServerError()`, refusals and idempotent replay for all three
dispatchers. New adapters should follow it.

## 4. What each policy needs proven

### Timeout / time limiter
- A call slower than the limit is abandoned at the limit, not at the socket timeout.
- The caller sees the mapped outcome (`ERROR`, retryable), never a raw exception.
- **Money-path assertion:** a timeout on `capture` does **not** retry. Ambiguity
  about whether the provider captured must not be resolved by trying again.

Drive with the mock's `slow` and `timeout` scenarios.

### Retry
- Retries only on connect failure, 5xx and timeout — **never** on a 4xx business
  decline. A declined card retried three times is three declines and a slower
  checkout.
- Backoff is exponential with jitter; attempts stop at the configured maximum.
- Total elapsed time stays inside the time limiter.
- **Idempotency holds:** a retried Stripe call reuses the same `Idempotency-Key`,
  and the mock replays the first outcome rather than creating a second charge.

Drive with `flaky` (fails N then succeeds) to assert both that it recovers and how
many attempts it took.

### Circuit breaker
- Opens once the failure rate crosses the threshold inside the sliding window.
- While open, calls short-circuit **without reaching the network** — assert against
  the mock's `GET /_control/requests` that no request arrived.
- Transitions to half-open after the wait duration, and a success closes it.
- The configured fallback runs (fail the request for payments; outbox-queue for
  notifications).

### Instance isolation — the one most likely to be wrong
- Tripping `payment-razorpay` leaves `payment-stripe` closed.
- **Tripping `logistics-ACME-3PL` leaves `logistics-OTHER-3PL` closed.** Endpoints
  come from `fulfilment_partner` rows and several partners run at once; a shared
  breaker would let one failing operator stop parcels going to a healthy one. This
  needs an explicit test with two partner rows — it is the failure mode a
  single-partner test suite will never catch.

## 5. Test shapes

**Deterministic, never timing-dependent where avoidable.** Prefer driving state
through the mock's control plane and asserting on breaker metrics over sleeping.

Use Resilience4j's own test hooks rather than wall-clock waits:

- `circuitBreaker.transitionToOpenState()` to assert short-circuit behaviour
  directly, instead of generating enough real failures to trip it.
- A test `CircuitBreakerConfig` with a small window (say 5 calls) so trip conditions
  are reachable in a handful of requests.
- Assert on `circuitBreaker.getMetrics()` rather than on elapsed time.

Reserve real flakiness for one end-to-end test per policy; use synthetic transitions
for the rest. A suite that sleeps through a 30-second open-state window is a suite
people start skipping.

## 6. Chaos scenarios (needs commerceapimocks)

| Scenario | Driven by | Expected |
|---|---|---|
| Payment gateway wholly down | `razorpay` → `http_5xx` | breaker opens; checkout surfaces a clear failure; no partial order |
| Gateway slow but alive | `slow` beyond the limiter | time limiter fires; no thread pool exhaustion |
| Gateway flapping | `flaky` | retry absorbs it; breaker stays closed; customer sees nothing |
| One 3PL down, one healthy | two partner rows, one `http_5xx` | only the failing partner's breaker opens |
| Vendor rejects after accepting | `cancelled` callback | order re-sourceable; stock reservation released |
| Notification provider down | `notification` → `http_5xx` | order completes; message falls back to the outbox and retries |
| Mock unreachable entirely | stop the container | connect failure path, not a hang |

The last one matters more than it looks: "the mock is down" is the most common
lower-environment failure, and it must look like a normal connect failure rather
than a hang that blocks a CI job.

## 7. Observability

Resilience4j publishes to Micrometer. These are exposed now — note that only
`/actuator/health` is public; `circuitbreakers` and `metrics` require
authentication, which is deliberate:

- `resilience4j.circuitbreaker.state` per instance
- `resilience4j.circuitbreaker.calls{kind=successful|failed|not_permitted}`
- `resilience4j.retry.calls{kind=successful_with_retry|failed_with_retry}`

`not_permitted` climbing is the signal that a breaker is open and shedding load —
the single most useful number when an integration degrades in production.

Breaker state is on the health endpoint (`management.health.circuitbreakers.enabled`),
reported as its own component rather than dragging overall health DOWN — an open
breaker on one provider does not make the instance unfit to serve traffic.

Every outbound call also emits one structured line carrying `integration`,
`instance`, `operation`, `result`, `durationMs`, `circuitBreaker` state and the
`correlationId` already in the MDC. Bodies, headers and provider references are
deliberately never logged: they carry card details, tokens and credentials.

## 8. What these tests do not prove

- **That the real provider behaves like the mock.** The mock encodes our *reading*
  of the contract. Only a sandbox run against the provider validates that. Keep a
  contract-drift fixture per provider and re-check it when a provider announces API
  changes.
- **That signature verification works.** The mock signs callbacks with a development
  secret. A green mock run shows the platform accepts a correctly-signed callback
  and rejects an unsigned one; it says nothing about the real HMAC. See
  `COMMERCE_API_MOCK_ARCHITECTURE.md` §9.5.
- **Capacity.** These are correctness tests. Thread-pool sizing and bulkhead limits
  under real concurrency need a load test, which is separate work.
