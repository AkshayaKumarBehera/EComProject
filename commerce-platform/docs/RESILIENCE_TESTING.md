# Resilience Testing

How to prove the Resilience4j layer actually behaves — and why the mock server is
necessary but not sufficient for it.

## 1. Starting position

There is **no resilience layer today**. No circuit breaker, no retry, no bulkhead,
no time limiter anywhere in the build. Outbound calls have timeouts only, set on the
`RestTemplate` request factory. Concretely: a transient 502 from Razorpay fails a
customer's checkout outright, with no retry.

So everything below is tests for code that does not exist yet. They are the
acceptance criteria for Phase 1 of the implementation plan.

## 2. Two layers, and why both are needed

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

## 3. What each policy needs proven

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

## 4. Test shapes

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

## 5. Chaos scenarios worth running before a release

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

## 6. Observability to assert on

Resilience4j publishes to Micrometer, and `spring-boot-starter-actuator` is already
a dependency. Once wired, these should be visible and are worth asserting in at
least one test:

- `resilience4j.circuitbreaker.state` per instance
- `resilience4j.circuitbreaker.calls{kind=successful|failed|not_permitted}`
- `resilience4j.retry.calls{kind=successful_with_retry|failed_with_retry}`

`not_permitted` climbing is the signal that a breaker is open and shedding load —
the single most useful number when an integration degrades in production.

Expose breaker state on the actuator health endpoint so a degraded integration is
visible without reading logs.

## 7. What these tests do not prove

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
