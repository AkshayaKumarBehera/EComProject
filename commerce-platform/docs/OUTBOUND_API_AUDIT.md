# Outbound API Audit

A complete sweep of every call this backend makes to something it does not itself
run. Produced by inspecting all 16 Gradle modules for `RestTemplate`, `WebClient`,
`RestClient`, `FeignClient`, `OkHttpClient`, `HttpClient`, `HttpURLConnection`, SDK
client construction, `http(s)://` literals in source and configuration, and every
`@ConfigurationProperties` class carrying an endpoint, key or credential.

**Headline: five real outbound integrations exist. Not more.** Several integrations
commonly assumed present in a commerce platform — external tax determination,
address validation, fraud scoring, an external search service, an external identity
provider — have no counterpart in this codebase at all. They are listed below as
`DO_NOT_MOCK` / `UNKNOWN` with the reason, rather than being invented.

## 1. Inventory

| # | Integration | Current client | Endpoint | Method | Request | Response | Auth | Timeout | Retry | Used by |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | **Razorpay** (payments) | `RestTemplate` (`RazorpayGateway`) | `https://api.razorpay.com/v1` — `/orders`, `/payments/{id}/capture`, `/payments/{id}/refund` | POST | JSON | JSON (`JsonNode`) | HTTP Basic (`key-id`:`key-secret`) | 5s connect / 20s read | **none** | `PaymentService` → checkout, refunds, `PaymentCaptureOnDispatch` |
| 2 | **Stripe** (payments) | `RestTemplate` (`StripeGateway`) | `https://api.stripe.com/v1` — `/payment_intents`, `/payment_intents/{id}/capture`, `/payment_intents/{id}/cancel`, `/refunds` | POST | form-urlencoded | JSON (`JsonNode`) | Bearer `secret-key` + `Idempotency-Key` header | 5s connect / 20s read | **none** | same as above |
| 3 | **AWS S3** (media storage) | AWS SDK v2 `S3Client` | AWS, or `media.storage.s3.endpoint-override` | SDK (PUT/GET/DELETE object) | bytes + metadata | SDK model | AWS default credential chain | SDK default | SDK default | `MediaAssetService` uploads, variant generation |
| 4 | **3PL logistics** (fulfilment) | `RestTemplate` (`ThirdPartyLogisticsDispatcher`) | per-partner `fulfilment_partner.endpoint_url` — `/shipments`, `/shipments/prepare` | POST | JSON | JSON | `X-Partner-Credential-Ref` header (secret-manager reference) | 5s connect / 15s read | **none** | `ConsignmentDispatchService` |
| 5 | **Drop-ship vendor** (fulfilment) | `RestTemplate` (`DropShipVendorDispatcher`) | per-partner `fulfilment_partner.endpoint_url` — `/orders` | POST | JSON | JSON | same as above | 5s connect / 15s read | **none** | `ConsignmentDispatchService` |

### Ports that exist but make no external call yet

These are real extension seams with a deliberate stub as the only implementation.
They are the cheapest integrations to mock, because the abstraction already exists
and nothing in the domain would change.

| # | Port | Only implementation | What a real provider would be |
|---|---|---|---|
| 6 | `NotificationSender` (`notification`) | `LoggingNotificationSender` — writes a log line | Email (SES/SendGrid), SMS gateway, WhatsApp BSP, push |
| 7 | `MalwareScanner` (`media`) | `NoOpMalwareScanner` — always reports clean | ClamAV daemon, or a cloud AV API |
| 8 | `PaymentGateway` (`payment`) | `StubPaymentGateway` — in-process, no HTTP | see §3, this one is an anti-pattern to retire |

### Inbound callbacks (not outbound, but part of the same integrations)

Listed because a mock server has to be able to *call these back* to exercise the
full loop — a mock that only answers requests cannot drive an async flow.

| Endpoint | Caller | Purpose |
|---|---|---|
| `POST /webhooks/payments/razorpay` | Razorpay | payment authorised/failed (HMAC-signed) |
| `POST /webhooks/fulfilment/shipped` | 3PL / vendor | parcel dispatched, carrier + tracking |
| `POST /webhooks/fulfilment/delivered` | 3PL / vendor | delivered — the only way an order reaches `DELIVERED` |
| `POST /webhooks/fulfilment/partial` | 3PL / vendor | short-shipped; remainder back-ordered |
| `POST /webhooks/fulfilment/cancelled` | 3PL / vendor | parcel recalled before it moved |

## 2. Classification

| Integration | Class | Reason |
|---|---|---|
| Razorpay | **MOCK_REQUIRED** | Real money. Cannot be exercised in a lower environment; today the only alternative is `StubPaymentGateway`, which bypasses HTTP entirely and so tests none of the transport, JSON or error handling. |
| Stripe | **MOCK_REQUIRED** | As above. Also the second provider, so it is what proves the routing seam works. |
| 3PL logistics | **MOCK_REQUIRED** | No operator contracted. Already has an in-process simulator (see §3). |
| Drop-ship vendor | **MOCK_REQUIRED** | No vendor onboarded. Same simulator. |
| `NotificationSender` | **MOCK_REQUIRED** | Sending real email/SMS from a lower environment is an incident, not a test. A mock also makes delivery-receipt and bounce paths reachable, which a log line never will. |
| AWS S3 | **MOCK_OPTIONAL** | Already solvable without this module: `media.storage.s3.endpoint-override` exists precisely so LocalStack or MinIO can be pointed at. Re-implementing the S3 protocol in a Spring controller would be strictly worse than either. Mock only the *failure* behaviours LocalStack cannot easily produce. |
| `MalwareScanner` | **MOCK_OPTIONAL** | Cheap to add (one bean), but nothing depends on a real verdict yet. Worth it mainly to make the "infected upload" branch reachable. |
| Postgres full-text search | **INTERNAL_API** | `PostgresProductSearchService` runs inside the same database. No external search service exists; `search` is not an integration. |
| Billing / GST | **INTERNAL_API** | `billing` is invoice numbering and credit notes against local tables. There is no GSTN filing or e-invoicing API call anywhere. |
| Identity / JWT | **INTERNAL_API** | Tokens are self-issued and self-verified by the `user` module. No external IdP, OAuth provider or social login. |
| Outbox dispatch | **INTERNAL_API** | In-process scheduled poller over a local table. |
| External tax determination | **DO_NOT_MOCK** | Does not exist. `store.external_tax_enabled` is a flag with no client behind it; tax is computed locally from GST rules. Mocking it would mean inventing a provider contract first. |
| Address validation | **DO_NOT_MOCK** | Does not exist. `store.customer_allowed_to_ignore_suggestions` implies a validator, but no client was ever written. |
| Fraud / recommendations / analytics / marketplaces / ERP / CRM / currency | **DO_NOT_MOCK** | No client, no properties, no dependency. Zero occurrences in the repository. |
| CMS / content | **DO_NOT_MOCK** | No CMS module exists (already recorded in the Store Management notes). |

**Nothing is classified `UNKNOWN`.** Every HTTP client and SDK construction in the
repository was traced to a named integration above.

## 3. Findings that shape the design

**a. Resilience4j is entirely absent.** No circuit breaker, no retry, no
bulkhead, no time limiter anywhere in the build or the source. Outbound calls have
*timeouts only*, set on the `RestTemplate` request factory, and **no retry at all**
— a transient 502 from Razorpay fails a customer's checkout outright today. This is
net-new work, not a refactor.

**b. An in-process mock server already exists and is the seed for this module.**
`DispatchSimulatorController` (added with the fulfilment work) serves
`/simulator/v1/3pl/**` and `/simulator/v1/vendor/**` inside the main application,
and the 3PL and vendor dispatchers already call it over real HTTP because their
endpoint comes from a `fulfilment_partner` row. Extracting it into
`commerceapimocks` is a near-zero-risk migration: the dispatchers do not change,
only the `endpoint_url` data does. It also **removes a `permitAll` surface from the
production application**, which is a security improvement independent of this work.

**c. Two of the five integrations are already endpoint-switchable.** Razorpay and
Stripe read `base-url` from configuration, and S3 reads `endpoint-override`. The
"point it at the mock" mechanism the target architecture calls for is therefore
already half-present; what is missing is that it is per-provider and ad hoc rather
than one resolver with one policy.

**d. `StubPaymentGateway` is the pattern the target architecture explicitly warns
against.** It is selected by *bean presence* — a different implementation class
chosen at wiring time — so the mock path and the real path execute different Java.
Everything the real adapter does (HTTP, auth headers, form encoding, JSON parsing,
`HttpStatusCodeException` handling, `Idempotency-Key`) is untested when the stub is
in play. Under the proposed design it is retired in favour of pointing
`base-url` at `commerceapimocks`, so `RazorpayGateway` itself runs in both
environments. See `COMMERCE_API_MOCK_ARCHITECTURE.md` §4.

**e. Circuit breakers cannot be per-integration-type for fulfilment.** 3PL and
vendor endpoints come from `fulfilment_partner` rows — several partners are
expected simultaneously, and each is a separate remote system. One failing operator
must not open a breaker that stops parcels going to a healthy one. Breaker instance
keys must include the partner code. This is specific to this codebase's data model
and is easy to get wrong.

**f. Idempotency semantics already exist and must survive the mock.** Stripe sends
`Idempotency-Key`; the fulfilment dispatchers carry `idempotencyKey` in the request
body and `OwnedDcDispatcher` replays by it. A mock that ignores these would let a
double-dispatch or double-charge bug pass every lower-environment test — the exact
failure mode `StubPaymentGateway`'s own javadoc warns about.

## 4. What is *not* in scope

- **Storefront and Backoffice.** Both are Angular applications that call this
  backend only. Neither makes third-party browser-side calls that this module would
  serve. (Fonts/CDN assets are static hosting, not APIs.)
- **Postgres, and the outbox.** Infrastructure this deployment runs itself.
- **Anything in the `DO_NOT_MOCK` rows above**, until a real client for it exists.
  Building a mock for an integration whose contract nobody has agreed produces a
  fixture that will be wrong in a way nothing detects.
