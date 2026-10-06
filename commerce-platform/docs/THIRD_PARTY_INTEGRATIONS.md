# Third-party integrations (`3PIntegration`)

Every call that leaves the platform lives in one Gradle module,
`commerce-platform/backend/3PIntegration` (Java package
`com.fashion.commerce.integration`). Every provider-specific detail lives there
too: endpoints, credentials, signatures and wire formats.

Business modules don't know which provider serves them. Each module declares
a port in its own `api` package, and the module implements it:

| Integration | Package | Implements (port) | Owned by |
|---|---|---|---|
| Razorpay gateway + webhook signatures | `integration.payment.razorpay` | `PaymentGateway`, `WebhookSignatureVerifier` | payment |
| Stripe gateway + webhook signatures | `integration.payment.stripe` | `PaymentGateway`, `WebhookSignatureVerifier` | payment |
| 3PL courier | `integration.fulfilment` | `FulfilmentDispatcher` (`THIRD_PARTY_3PL`) | sales |
| Drop-ship vendor | `integration.fulfilment` | `FulfilmentDispatcher` (`DROP_SHIP_VENDOR`) | sales |
| Headless CMS | `integration.cms` | `ExternalContentDirectory` | content |
| Amazon S3 media storage | `integration.storage.s3` | `StorageProvider` (`s3`), reading `ObjectStorageSettings` | media |
| AWS SNS/SQS events | `integration.events.aws` | `OutboxEventPublisher` | shared (outbox) |
| OpenSearch / Elasticsearch | `integration.search` | `SearchClusterClient` | search |

The outbound-call framework every adapter uses lives here as well:

- **`integration.endpoint`:** `ExternalApiEndpointResolver` decides, per
  integration, whether to call the real provider or `commerceapimocks`. See
  [EXTERNAL_API_CONFIGURATION.md](EXTERNAL_API_CONFIGURATION.md).
- **`integration.resilience`:** `ResilientHttpExecutor` wraps every call with a
  circuit breaker, retry, bulkhead and a one-line outbound log. See
  [RESILIENCE_TESTING.md](RESILIENCE_TESTING.md).
- **`integration.http.BoundedRestTemplates`:** every client has explicit
  connect and read timeouts.

## What stayed in the business modules

Business decisions stay with the module that owns them. Only the provider
side moved.

- **payment:** the gateway registry and the stub gateway. Also webhook
  *processing*: landing a callback once and posting it to the ledger. The
  webhook services ask the provider's `WebhookSignatureVerifier` first and
  refuse in the same way as before: no secret configured → 503, bad
  signature → 401, both before anything is stored.
- **sales:** the dispatcher registry and the own-warehouse dispatcher.
- **content:** locally authored content, and how local and external content
  combine.
- **media:** local storage, the storage registry, and what the S3 location
  is (Media Settings over `media.storage.s3`), exposed as `ObjectStorageSettings`.
- **search:** the index mapping, query translation and indexing. Only the
  HTTP calls go through `SearchClusterClient`.

## Rules (enforced by `ModuleBoundaryTest`)

1. **Nothing depends on this module.** No class outside
   `com.fashion.commerce.integration` may import from it. `app` puts it on
   the classpath so its adapters are found, and never names it.
2. **It uses only other modules' `api` packages,** like any other outside
   caller.
3. **Outbound HTTP and the AWS SDK appear nowhere else.** `RestTemplate`,
   `RestClient` and `software.amazon.awssdk` are refused outside this module.
   A call that bypassed it would have no breaker, no retry policy and no
   outbound log line.

## Adding an integration

1. Declare the port in the owning module's `api` package. It should be named
   for what the business needs (`FulfilmentDispatcher`), not for the provider.
2. Implement it here, under `integration.<area>.<provider>`. Make HTTP calls
   through `ResilientHttpExecutor`, with the base URL from
   `ExternalApiEndpointResolver`.
3. Register it as a bean behind its own switch. Configuration keys stay in
   the owning area's namespace (`commerce.payment.<provider>.*`,
   `external-apis.integrations.<name>`).
4. Add its circuit breaker, retry and bulkhead to `resilience4j.*.configs`,
   and a mock to `commerceapimocks` if lower environments need one.

Configuration keys didn't change when the adapters moved, so existing
deployments need no changes.
