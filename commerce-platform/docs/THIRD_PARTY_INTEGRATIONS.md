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
| Captcha (reCAPTCHA, hCaptcha, Turnstile) | `integration.captcha` | `CaptchaVerifier` | user |
| Okta staff sign-in (generic OpenID Connect) | `integration.identity` | `OidcProvider` | user |

The outbound-call framework every adapter uses lives here as well:

- **`integration.endpoint`:** `ExternalApiEndpointResolver` decides, per
  integration, whether to call the real provider or `commerceapimocks`. See
  [EXTERNAL_API_CONFIGURATION.md](EXTERNAL_API_CONFIGURATION.md).
- **`integration.resilience`:** `ResilientHttpExecutor` wraps every call with a
  circuit breaker, retry, bulkhead and a one-line outbound log. See
  [RESILIENCE_TESTING.md](RESILIENCE_TESTING.md).
- **`integration.http.BoundedRestTemplates`:** every client has explicit
  connect and read timeouts.

## Switching integrations on and off

One file holds every switch:
[`3PIntegration/src/main/resources/3p-integration.yml`](../backend/3PIntegration/src/main/resources/3p-integration.yml).
`application.yml` imports it, so it applies in every environment. Edit it to
change the default, or override a single value per environment with the
environment variable beside it, or on the command line:

```bash
COMMERCE_STRIPE_ENABLED=true ./gradlew :app:bootRun
java -jar app.jar --commerce.fulfilment.drop-ship-vendor.enabled=off
```

Booleans accept `true/false`, `on/off` and `yes/no`; anything else stops
startup.

| Integration | Property | Environment variable | Default |
|---|---|---|---|
| Razorpay | `commerce.payment.razorpay.enabled` | `COMMERCE_RAZORPAY_ENABLED` | off |
| Stripe | `commerce.payment.stripe.enabled` | `COMMERCE_STRIPE_ENABLED` | off |
| 3PL courier | `commerce.fulfilment.third-party-logistics.enabled` | `COMMERCE_FULFILMENT_3PL_ENABLED` | **on** |
| Drop-ship vendor | `commerce.fulfilment.drop-ship-vendor.enabled` | `COMMERCE_FULFILMENT_DROP_SHIP_ENABLED` | **on** |
| Headless CMS | `commerce.content.external-pull-enabled` | `COMMERCE_CONTENT_EXTERNAL_PULL_ENABLED` | on |
| Amazon S3 media storage | `media.storage.s3.enabled` | `MEDIA_S3_ENABLED` | **on** |
| AWS SNS/SQS events | `commerce.events.aws.enabled` | `AWS_EVENTS_ENABLED` | off |
| OpenSearch / Elasticsearch | `commerce.search.engine` = `opensearch` \| `elasticsearch` (on) \| `postgres` (off) | `COMMERCE_SEARCH_ENGINE` | postgres (off) |
| Captcha | `commerce.captcha.provider` = `recaptcha` \| `hcaptcha` \| `turnstile` (on) \| `none` (off) | `COMMERCE_CAPTCHA_PROVIDER` | none (off) |
| Okta staff sign-in | `commerce.identity.okta.enabled` | `COMMERCE_OKTA_ENABLED` | off |

The same file also holds the other "which one" switches: media storage
(`media.storage.provider`: `local` or `s3`) and, per integration, whether it
talks to the real provider or `commerceapimocks`
(`external-apis.default-mode` and `external-apis.integrations.<name>.mode`).
A production profile still refuses to start with anything in MOCK mode.

The three marked **on** in bold had no switch before (the courier, the vendor
and S3); they default to on, which is what they did. Every other key kept its
name and environment variable, so existing deployments are unaffected.

**What "off" does.** The adapter is not created, and what it served keeps
working through the platform's own implementation:

| Off | Still available |
|---|---|
| Razorpay / Stripe | the stub gateway; a callback from the provider is refused with 503 (no secret), not lost to a missing verifier |
| 3PL courier / drop-ship vendor | the platform's own warehouses; a partner of the switched-off mode is refused at dispatch (422) |
| Headless CMS | locally authored content (needs `commerce.content.local-delivery-enabled` on) |
| S3 | local media storage |
| AWS events | the local outbox dispatcher |
| OpenSearch / Elasticsearch | PostgreSQL search |
| Captcha | no provider: a store that switches its check on then **refuses** registration instead of skipping it (see [CAPTCHA_AND_EXPRESS_CHECKOUT.md](CAPTCHA_AND_EXPRESS_CHECKOUT.md)) |
| Okta | no "Sign in with Okta" button; email and password sign-in is always available (see [STAFF_SINGLE_SIGN_ON.md](STAFF_SINGLE_SIGN_ON.md)) |

Asking for something that is off fails loudly with a message naming it. It
never falls back quietly to another route, which would pretend the third party
answered. A contradiction stops startup, for example `media.storage.provider=s3`
while `media.storage.s3.enabled=false`.

**See what is running.** Startup logs every integration as ON or OFF:

```
Third-party integrations:
  razorpay                     OFF  commerce.payment.razorpay.enabled
  3PL courier                  ON   commerce.fulfilment.third-party-logistics.enabled
  ...
```

The report prints states only, never addresses or credentials.

**Keeping it honest.** `Integration.java` defines each switch once (its
property, default and rule). The adapters use it through
`@ConditionalOnIntegration`, the startup report prints from it, and a test
fails if `3p-integration.yml` is missing a switch or documents a different
default than the code assumes.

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
3. Add it to the `Integration` enum, register it behind
   `@ConditionalOnIntegration`, and add its switch to `3p-integration.yml`
   (a test fails until the file and the enum agree). Other configuration keys
   stay in the owning area's namespace (`commerce.payment.<provider>.*`,
   `external-apis.integrations.<name>`).
4. Add its circuit breaker, retry and bulkhead to `resilience4j.*.configs`,
   and a mock to `commerceapimocks` if lower environments need one.

Configuration keys didn't change when the adapters moved, so existing
deployments need no changes.
