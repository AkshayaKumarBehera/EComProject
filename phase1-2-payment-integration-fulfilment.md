# Phase 1+2 Discovery: Payment / Integration / Messaging / Fulfilment Layer

Source repo: `CXCOMCL2211/hybris` (SAP Commerce / hybris, DTNA Truck Parts B2B).
Scope: `bin/custom/{isvpayment*, dtpayservices, daimlerpunchoutaddon, daimler/daimlerintegration,
daimler/daimlerfulfilmentprocess, isvfulfilmentprocess, esdbmessages*, commerce-db-sync, resilience4y, facadecache}`.

Goal: extract the **reusable integration mechanisms**, not the DTNA business content, so they can be
reimplemented in Spring Boot (Kafka, Redis, resilience4j, REST) for a multi-store Indian fashion platform.

---

## 1. Extension Inventory

| Extension | Purpose | Key ItemTypes | Key Services/Strategies/Adapters | Key Facades/Controllers | Events/Jobs/Message flows | Business Capability |
|---|---|---|---|---|---|---|
| **isvpayment** | Core SAP/Cybersource "ISV" payment connector — REST client SDK wrapper, gateway-agnostic transaction/entry model, request/response converter framework | `IsvMerchant`, `IsvMerchantProfile` (SOP/HOP/VCO/REST), `IsvMerchantPaymentConfiguration`, `IsvPaymentConfiguration`, `IsvPaymentTransaction`/`IsvPaymentTransactionEntry` (extend platform `PaymentTransaction`/`Entry`), `IsvPaymentInfo`/`IsvPayPalPaymentInfo`/`IsvAlternativePaymentInfo`/`IsvVisaCheckoutPaymentInfo`, `IsvAlternativePaymentOption`, enums `PaymentType`, `AlternativePaymentMethod`, `IsvAlternativePaymentStatus`, `PaymentTransactionType`, `MerchantProfileType` | `CorePaymentServiceExecutor` (extends vendor `DefaultPaymentServiceExecutor` from a closed-source `isv.cjl.payment` library), one `*RequestConverter` per {payment-method × operation} pair (creditcard/paypal/paypalso/applepay/googlepay/visacheckout/alternative × Authorization/Capture/Refund/Void/Sale/CheckStatus/…), `BaseRestService<R,S>` (resilience4y-wrapped REST call template), `FlexTokenService`/`DynamicValidatingFlexTokenService` (Flex Microform JWT/tokenization verification), `PaymentTransactionCreator` (Persistent/Transient variants), `PaymentConfigurationResolver` hierarchy (merchant → payment → alternative-payment config resolution chain) | n/a (service extension; UI lives in the addons) | `IsvConversionReportPollingCronJob` (Daily/OnDemand), `IsvAlternativePaymentOptionsCronJob`, `IsvAlternativePaymentUpdateOrderStatusJob`, `ReportListener`/`ProcessConversionReportListener` (async-payment status reconciliation via polling, not push) | Gateway abstraction + transaction ledger for card/wallet/ABP payments |
| **isvpaymentaddon** | Storefront checkout UI/controllers for the gateway (base, payment-method agnostic) | — | `PaymentController`, `CheckoutController`, `PaymentMethodCheckoutStepController`, `PaymentResponseController` (return-URL handler for redirect flows), `SopController`/`HopController`/`SecureAcceptanceController` (Silent Order Post / Hosted Order Page redirect pattern), `AlternativePaymentsController`, `ApplePayController`, `GooglePayController`, `AlipayStubController`, `PayPalController` | above controllers | n/a | Redirect / hosted-page checkout UI |
| **isvb2bpaymentaddon** | B2B-specific payment addon: account/PO-based ("non-card") payment, replenishment orders | `ReplenishmentInfo` (jalo) | `IsvB2BAcceleratorCheckoutFacade`, `ReplenishmentCheckoutFacade`, `B2bPaymentAuthorizationHelper`, `IsvAuthorizePaymentAction`/`IsvSetBookingLineEntriesAction` (business-process actions), `B2BCheckAuthorizeOrderPaymentAction`, `B2BTakePaymentAction`, `CheckPaymentIsNotAccountBasedAction` | `PaymentTypeCheckoutStepController`, `ReplenishmentCheckoutController`, `SummaryCheckoutStepController` | Feeds into fulfilment-process actions (see below) | Account-based / PO / replenishment checkout for B2B buyers |
| **isvb2cpaymentaddon** | B2C-specific payment addon: card tokenization UI + APM redirects | — | `FlexMicroformController` (client-side iframe tokenization, PCI SAQ-A pattern), `KlarnaController`, `VisaCheckoutController` | `IsvCartPageController`, `SummaryCheckoutStepController` | n/a | Card/APM checkout UX for B2C |
| **isvpaymentautomation** | Gradle-based test-automation module (Cucumber/Selenium style) for the payment addons | — | — | — | — | QA tooling, not a runtime pattern |
| **isvpaymentsampledata** | ImpEx sample data — merchant/profile/config records, sample credentials, demo alternative-payment options | uses isvpayment types | — | — | ImpEx-driven setup jobs | Demo/test fixture data |
| **dtpayservices** | A **second, independent** payment/marketplace gateway integration ("DT Pay") — hosted checkout + multi-seller fund distribution, layered on top of `isvpayment`'s resilience wiring | `DtPayMerchantConfig`, `LegalEntityConfig` (per-country legal entity, `dtPaySellerAccountId`, cart threshold), extends `B2BUnit`/`BaseStore`/`B2BCustomer` with `dtPayCustomerId(ByCountry)` / `dtPayMerchantConfig` | `DtPayHostedCheckoutService` (redirect/hosted-page pattern again), `CreateOrderService`/`CreatePaymentService`/`GetOrderService`/`GetPaymentService`/`VoidPaymentService`/`RemovePaymentMethodService`, `DtPayDistributionCalculationService`/`LegalEntityConfigResolver` (**split-payment / marketplace fund distribution across legal entities — commission, position calculation**), `DtPayWebhookIdempotencyService`/`Dao` (**record-if-absent webhook dedup**), `BaseRestService`/`BaseSolutionsRestService` (same resilience4y-wrapped-OkHttp pattern as isvpayment) | — | Webhook receiver + idempotency table (DB-backed dedup key, not queue-backed) | Marketplace-style payment gateway with per-seller/legal-entity fund distribution — **the most fashion-marketplace-relevant piece in the whole set** |
| **daimlerpunchoutaddon** | B2B procurement punchout (cXML, OCI-adjacent) — lets a dealer's external e-procurement system open a pre-authenticated hybris session, browse a catalog, and return a cart via cXML PunchOutOrderMessage | none (no items.xml content) | `CXMLJaxb2MessageConverter`, `PunchOutUserAuthenticationStrategy`/`PunchOutUserGroupSelectionStrategy` (SetupRequest → auto-provision/select buyer identity), `PunchOutAuthenticationProvider` (Spring Security auth for inbound cXML POST) | `DefaultPunchOutController`, `DefaultPunchOutSetUpController`, `DefaultInspectCartController`, `DefaultPurchaseOrderController` | Synchronous HTTP POST of cXML payload → session bootstrap → cart handoff | B2B procurement punchout — **DTNA/DVCM-specific, DROP** |
| **daimler/daimlerintegration** | Large outbound/inbound integration hub to DTNA backend systems: SAP order feed (CBFC), closed-loop order confirmation (SOAP/WSDL), PRISM VIN/coverage pricing, AEM DAM part imagery, Azure batch file upload, hot-folder file-drop EDI | numerous DTNA-specific types (not itemized here — out of scope) | `DefaultDaimlerCbfcOrderSubmissionService`/`CreateSalesOrderService`/`InvoiceFeedbackService` (order → external ERP populators: Header/Items/Partners/Conditions), `DaimlerClosedLoopOrderCreateService` (SOAP/WSDL), `AzureBatchFilesUploader`, `VinKeyGenerator`/`PrismCoveragePriceCacheKeyGenerator` (custom cache-key strategies), hot-folder Spring configs (`hot-folder-dtna-spring.xml`, `hot-folder-media-spring.xml`) | — | **No JMS/Kafka/AMQP anywhere in repo.** Async behavior = CronJob polling + hot-folder (file-drop/SFTP) import, not message brokering | Outbound ERP/DMS integration, VIN decoding, part-catalog media sync — **DTNA-specific content, but the adapter/populator/cache-key SHAPE is reusable** |
| **daimler/daimlerfulfilmentprocess** | Order/consignment/return business-process (BPM-style workflow) orchestration for DTNA's own order model (parallel track to `isvfulfilmentprocess`) | process XML state machines only | `AbstractSendConsignmentToWarehouseAction`, `AllowShipmentAction`, `CancelConsignmentAction`, `ConfirmConsignmentPickupAction` | — | Process definitions: `dtna-order-process*.xml`, `dtna-consignment-process*.xml`, `return-process.xml`, `solutions-*-process.xml` (multiple versioned variants v02–v08) — hybris Process Engine XML with `<wait><event>` steps for async callbacks | Order/consignment/return saga orchestration, DTNA order model flavor |
| **isvfulfilmentprocess** | The **generic** payment-aware order/consignment/return process — cleaner, gateway-agnostic version of the above, wired to the isvpayment transaction/strategy model | process XML only | `PaymentOperationStrategy` (interface: `execute(order, transaction)`, `getPaymentType()`, `getPaymentMethod()` — clean strategy-pattern plugin point), per-method `TakePaymentStrategy`/`RefundStrategy`/`AuthorizationReversalStrategy` impls (CreditCard/PayPal/ApplePay/GooglePay/Klarna/VisaCheckout/WeChatPay), order-split strategies `SplitByWarehouse`/`SplitByDeliveryMode`/`SplitByPoS`/`SplitByEntryDeliveryAddress`/`SplitByAvailableCount`, `Warehouse2ProcessAdapter`/`MockProcess2WarehouseAdapter` (WMS integration adapter interface + mock), fraud-check/manual-review actions, `CleanUpFraudOrderJob` | — | `order-process.xml` is a clean BPM saga: checkOrder → checkPaymentType → (branch by payment type) → authorize/reserve → fraud-check → **wait for async event** (`${process.code}_checkAlternativePaymentStatus`, `${process.order.code}_ReviewDecision`) → splitOrder → per-consignment sub-saga → takePayment/capture. `consignment-process.xml` similarly waits on warehouse status events. | **This is the cleanest, most reusable fulfilment orchestration pattern in the repo** |
| **esdbmessagesservices / esdbmessagesbackoffice / esdbmessagesaddon** | **NOT async messaging.** A DB-backed, business-user-editable i18n/label override system: a Spring `MessageSource` (`DatabaseMessageSource`) that resolves message codes from DB (`MessageBundle`, `FlexibleMap` item types) before falling back to properties-file bundles, backed by a hybris region-cache with an `InvalidationListener` that clears cache on DB write | `MessageBundle` (code+localized value), `FlexibleMap` (group/code/value/position — a generic key-value CMS table) | `DatabaseMessageSource extends AbstractMessageSource`, `MessageBundleFacade`/`Service`/`Dao`, `DbMessageInvalidationListener` (cache invalidation on write) | Backoffice cockpit for business users to edit UI copy | Cache invalidation via hybris `InvalidationListener`, not pub/sub messaging | CMS-editable label/translation override — misnamed; **not a messaging/eventing candidate for Kafka** |
| **commerce-db-sync (commercedbsync, commercedbsynchac, commercedbsynctest)** | Upstream **SAP open-source tool** (`SAP/sap-commerce-db-sync`) for table-to-table DB replication between two hybris instances or hybris → external DB, used for on-prem→cloud data migration and ongoing analytics replication | tool-internal sync metadata types | JDBC-level batch table copy, cronjob-driven | HAC UI extension | Cronjob-driven batch replication | Infra/migration tooling — **not domain logic; N/A for a greenfield Spring Boot build (use Flyway/Liquibase + native pipeline instead)** |
| **resilience4y** | Hybris-native wrapper directly exposing **Resilience4j** primitives (CircuitBreaker, Bulkhead, RateLimiter, Retry, TimeLimiter) as named "profiles", config-driven via hybris `ConfigurationService` properties (`resilience4y.<profileName>.<protectionType>.<attribute>`) | none (item types unused, config-driven only) | `Resilience4yService` (`protectCallable`, `protectRunnable`, per-profile `getCircuitBreaker/Bulkhead/RateLimiter/Retry/TimeLimiter`), `*ConfigBridge` classes (map hybris properties → resilience4j `*Config` objects), `ProtectionConfiguredEvent`/`ProtectionRemovedEvent` (hot-reload of profiles), `JMXMetricsStrategy` (Dropwizard metrics → JMX) | HAC monitoring UI (`resilience4yhac`) | Config hot-reload via hybris event bus; JMX metrics export | **Directly portable** — this is resilience4j, just accessed through a hybris config bridge instead of Spring Boot's `application.yml` |
| **facadecache** | Generic caching decorator for facade method results, backed by EhCache 3, keyed by method signature + arguments | none (item types unused) | `CachingFacade` (marker/base for cacheable facades), `FacadeCacheKeyStrategy`/`DefaultFacadeCacheKeyStrategy` (`ClassAwareKeyGenerator`, `FacadeCacheKey` — reflection-based cache-key generation from method + args), `CacheCreationStrategy`/`EhCacheCreationStrategy`, `CacheEnableStrategy` (per-cache on/off toggle), `CacheHelperLockingStrategy` (stampede protection — single-flight lock per key while loading) | — | — | Method-level result caching with a pluggable key strategy and load-locking — **conceptually = Spring Cache `@Cacheable` + Redis + a distributed lock (Redisson) for the single-flight behavior** |

---

## 2. Architecture Narrative

### 2.1 Payment authorization/capture/refund flow (isvpayment family)

The system is SAP's **ISV Cybersource connector**, built around a closed-source base library
(`isv.cjl.payment.*`, referenced but not present in the workspace — a "Commerce/CyberSource Java Library")
that defines the abstract `PaymentServiceExecutor` / `PaymentServiceRequest` / `PaymentServiceResult`
contract. `isvpayment` supplies the hybris-specific subclass (`CorePaymentServiceExecutor`) and everything
downstream:

1. **Request assembly** — for every {payment method} × {operation} combination there is a dedicated
   `*RequestConverter` (e.g. `creditcard/AuthorizationRequestConverter`, `paypal/RefundRequestConverter`,
   `applepay/strategies/DecryptionAuthRequestConverterStrategy`). These convert hybris domain objects
   (cart/order/paymentInfo) into vendor DTOs. This is a **strategy-per-capability matrix**, not a single
   generic payload builder — each gateway operation gets its own populator chain (there's even a dedicated
   `processinglevel/l2` and `l3` populator hierarchy for Level 2/3 card processing data, and per-network
   payload shaping for Amex/Visa/Mastercard/Discover Apple Pay decryption).
2. **Transport** — `BaseRestService<R,S>` is the single template-method chokepoint all REST calls go
   through. It wraps the actual vendor SDK call (`ApiSupplier<S>.get()`) in `resilience4yService.protectCallable(profileName, ...)`
   when a resilience profile is configured, else calls straight through. It also does response/request
   log-obfuscation (masks access tokens, transient tokens, JWTs) and cleans up temp mTLS PEM cert files.
   A **legacy Hystrix path also still exists** (`AbstractTenantAwareHystrixCommand`), suggesting the resilience
   layer was migrated over time from Hystrix to Resilience4j (`resilience4y`) without fully removing the old code.
3. **Response → transaction ledger** — `CorePaymentServiceExecutor.execute()` calls the vendor executor,
   then hands the result to a `PaymentTransactionCreator` (Persistent or Transient variant, chosen via
   `PaymentTransactionCreatorContext`) which creates an `IsvPaymentTransactionEntryModel` — extending the
   platform's native `PaymentTransaction`/`PaymentTransactionEntry` types with a generic `properties: StringMap`
   bag for gateway-specific fields (avoids needing new columns per gateway quirk).
4. **Merchant/config resolution** — `MerchantPaymentConfigurationResolver` → `PaymentConfigurationResolver`
   → `AbstractPaymentConfigurationResolver` chain resolves the right `IsvMerchant` + `IsvMerchantProfile`
   (SOP/HOP/VCO/REST profile types) + `IsvMerchantPaymentConfiguration` (site + paymentType + currency +
   channel scoped) — i.e., **multi-merchant, multi-site, multi-currency gateway credential resolution**,
   which is exactly the shape needed for a multi-store fashion platform (different payment credentials per
   brand/store/country).
5. **Redirect / hosted-page pattern** — two variants coexist:
   - *Silent Order Post / Hosted Order Page (SOP/HOP)*: browser is redirected to Cybersource's hosted page;
     `PaymentResponseController` in `isvpaymentaddon` is the return-URL handler that reconciles the outcome.
   - *Flex Microform*: a client-side JS iframe tokenizes the card in-browser; the server never sees the PAN.
     `DynamicValidatingFlexTokenService` fetches Cybersource's RSA public key (cached in-memory, keyed by
     `kid`), and verifies the JWT-signed capture-context/transient-token before trusting it — a textbook
     PCI-SAQ-A tokenization-verification pattern.
   - `dtpayservices` layers a **third, independent hosted-checkout redirect flow** ("DT Pay") on top,
     reusing the same `resilience4y`-wrapped `BaseRestService` pattern but talking to a different gateway
     that additionally does **marketplace fund distribution** (`DtPayDistributionCalculationService`,
     `LegalEntityConfig` with `dtPaySellerAccountId`, `Commission`/`Settlement`/`Distribution` DTOs) — i.e.
     split payments across multiple legal entities/sellers. It also has a proper **webhook idempotency**
     mechanism (`DtPayWebhookIdempotencyDao.recordIfAbsent(orderReference, eventCode)` — a DB unique-constraint
     dedup, not a message-broker dedup).
6. **B2B account-based payment** — `isvb2bpaymentaddon` treats "payment" as PO/account-based approval
   rather than a card charge: `B2BCheckAuthorizeOrderPaymentAction` / `B2BTakePaymentAction` plug into the
   same fulfilment-process action framework as the card flows, just with a no-op/approval-based strategy.

### 2.2 Resilience wrapping (resilience4y)

`resilience4y` is not a bespoke resilience implementation — it is a thin hybris-config bridge directly on
top of the `io.github.resilience4j` library (CircuitBreaker, Bulkhead, RateLimiter, Retry, TimeLimiter).
Profiles are named strings (e.g. `"cybersourceRest"`) configured via properties
(`resilience4y.<profile>.circuitbreaker.failureRateThreshold=50`, etc.), converted into resilience4j
`*Config` objects by `*ConfigBridge` classes, and held in per-type resilience4j `Registry` instances. Any
outbound call site gets protection by calling `resilience4yService.protectCallable(profileName, callable)`
— exactly the same call graph as decorating a `Supplier` with `CircuitBreaker.decorateSupplier(...)` in
vanilla resilience4j. Config changes fire `ProtectionConfiguredEvent`/`ProtectionRemovedEvent` for hot
reload without restart. This is the **single most directly portable piece** in the whole inventory: the
Spring Boot equivalent (`resilience4j-spring-boot3` + `application.yml` `resilience4j.circuitbreaker.instances.*`)
is a 1:1 conceptual match, and `@CircuitBreaker`/`@Retry`/`@RateLimiter` annotations replace the
`protectCallable` call-site wrapping.

### 2.3 Facade-level caching (facadecache)

`facadecache` decorates facade method calls with an EhCache-3-backed cache: a `FacadeCacheKeyStrategy`
builds a cache key from the class + method + arguments (`ClassAwareKeyGenerator`), a
`CacheCreationStrategy` provisions the EhCache region on demand, `CacheEnableStrategy` allows
per-cache toggling, and `CacheHelperLockingStrategy` provides single-flight (stampede-protection) locking
so concurrent misses for the same key don't all hit the backend simultaneously. There is no item-type or
persistence model — it's pure in-JVM/EhCache infrastructure. Conceptually this is exactly what Spring
Cache's `@Cacheable` abstraction does when backed by a `RedisCacheManager`, with the single-flight locking
being the one piece Spring Cache doesn't give for free (would need `Redisson`'s distributed lock or
`@Cacheable(sync = true)` for local-only single-flight).

### 2.4 "esdbmessages*" — not async messaging

Despite the "messages" naming and the `messages`/`queue`-adjacent expectation, this extension family is a
**database-backed i18n/label override system**, not an event bus. `DatabaseMessageSource` is a Spring
`AbstractMessageSource` that checks a DB table (`MessageBundle`) before falling back to properties-file
bundles, with a hybris `regioncache` layer and an `InvalidationListener` that clears the cache when the
underlying DB row changes (via hybris's cluster-wide cache-invalidation mechanism, not a message queue).
`FlexibleMap` is a generic group/code/value CMS table for the same purpose. **There is no JMS, Kafka, AMQP,
or any message-broker dependency anywhere in the entire `bin/custom` tree** (confirmed by repo-wide grep).
Async-looking behavior elsewhere in the system (payment status reconciliation, DTNA order feed) is achieved
via **CronJob polling** (`IsvConversionReportPollingCronJob`, `UpdateAlternativePaymentOrderStatusJob`) and
**hot-folder file-drop** (SFTP/filesystem watch, `hot-folder-dtna-spring.xml`) rather than a broker. Anywhere
this repo needs "push" semantics, it instead uses the hybris **Process Engine's `<wait><event>` construct**
(see 2.6) — an in-process pub/sub keyed by process code, not a durable external broker.

### 2.5 Punchout / EDI integration (brief, DROP)

`daimlerpunchoutaddon` implements the buyer-side of a **cXML punchout** procurement flow: an external
dealer procurement system (Ariba/Coupa-style) POSTs a `PunchOutSetupRequest` cXML document, which is
authenticated (`PunchOutAuthenticationProvider`, a Spring Security `AuthenticationProvider` keyed off
shared credentials embedded in the cXML header) and used to auto-select or provision a buyer identity
(`PunchOutUserAuthenticationStrategy`/`PunchOutUserGroupSelectionStrategy`), bootstrapping a pre-authenticated
storefront session. The buyer shops normally, then on "submit" the cart is serialized back into a
`PunchOutOrderMessage` cXML document and POSTed to the procurement system's `browserFormPostUrl`, which
completes the round-trip inside the buyer's own procurement/approval workflow. `CXMLJaxb2MessageConverter`
handles cXML ↔ Java (de)serialization via JAXB. This entire mechanism (cXML, shared-secret session
handoff, external PO system integration) is specific to enterprise B2B procurement between large fleets and
their commercial suppliers. **Fashion retail (B2C/B2B2C marketplace) has no equivalent counterpart — DROP.**
The only transferable idea is the general shape "authenticate an inbound partner request → mint a scoped
session → hand back a structured payload at handoff" — which is generic SSO/handoff plumbing, not worth
preserving as a named pattern.

### 2.6 Fulfilment process orchestration

Two parallel process-engine tracks exist: `daimlerfulfilmentprocess` (DTNA-specific order model, versioned
process XMLs v02–v08, likely accumulated over multiple go-lives) and `isvfulfilmentprocess` (the cleaner,
payment-gateway-agnostic one). Both use hybris's **Process Engine** — an XML-defined finite-state machine
where each `<action>` invokes a Spring-bean `Action` class returning a named transition, and `<wait><event>`
steps block the state machine until an external event with a matching name is published on the hybris event
bus (typically `${process.code}_someEventName`, published by an event listener or async job that observes
the actual outcome, e.g. `PickupConfirmationEventListener`, or the `waitCheckPayment` step listening for
`${process.code}_checkAlternativePaymentStatus`). `isvfulfilmentprocess`'s `order-process.xml` shows a clean
saga: checkOrder → branch on payment type → authorize/reserve amount → fraud-check (with a manual-review
wait state) → notify → **splitOrder** (via pluggable `SplitBy*` strategies — by warehouse, delivery mode,
point-of-sale, delivery address, or available stock count) → per-consignment sub-process → take payment
(via the `PaymentOperationStrategy` plugin interface, one impl per payment method) → ship. The
`Warehouse2ProcessAdapter` interface (with a `MockProcess2WarehouseAdapter` test double already present)
is the clean seam where an external WMS/3PL integration plugs in — send-to-warehouse, receive-status,
confirm-pickup are all separate `Action`s that call through this adapter and then wait for the corresponding
status event.

---

## 3. Domain Model — Restated Abstractly for Spring Boot / Fashion Retail

### 3.1 Payment transaction/authorization model (gateway-agnostic)

```
PaymentTransaction
  id, orderId, gatewayId (enum/string: RAZORPAY, STRIPE, PAYU, CASHFREE, ...)
  currency, requestedAmount
  paymentMethodType (CARD, UPI, WALLET, NETBANKING, COD, BNPL, GIFT_CARD, STORE_CREDIT)
  status (PENDING, AUTHORIZED, CAPTURED, PARTIALLY_CAPTURED, FAILED, VOIDED, REFUNDED, PARTIALLY_REFUNDED, DISPUTED, EXPIRED)
  entries: [ PaymentTransactionEntry ]     // append-only ledger, mirrors IsvPaymentTransactionEntry

PaymentTransactionEntry
  id, transactionId, type (AUTHORIZATION, CAPTURE, REFUND, VOID, SALE, CHECK_STATUS)
  amount, transactionStatus (ACCEPT/REVIEW/DECLINE — gateway-normalized, 3-value outcome)
  requestId / gatewayReferenceId (idempotency key sent to gateway)
  rawGatewayPayloadRef (pointer to raw request/response, NOT inline — for audit/replay, PII-scrubbed)
  properties: Map<String,String>           // escape hatch for gateway-specific fields, mirrors StringMap pattern
  createdAt
```
Key carried-over ideas: (a) append-only entry ledger rather than mutable status field — full audit trail
and replay-ability; (b) a generic string-map "properties" escape hatch per entry instead of a new column
per gateway, avoiding schema churn as gateways are added/swapped; (c) per-{method × operation} strategy
objects (`AuthorizeStrategy`, `CaptureStrategy`, `RefundStrategy`, `VoidStrategy` — one bean per gateway,
selected by `paymentMethodType`/`gatewayId`), matching `PaymentOperationStrategy`'s `execute()` +
capability-declaration shape almost exactly — this becomes a Spring `Map<String, PaymentOperation>` bean
lookup or a `@Component` + custom qualifier registry.

### 3.2 Async event/messaging model → Kafka topics

Nothing in the source system used a real broker — CronJob polling and file-drop stood in for messaging, and
the Process Engine's `<wait><event>` was the closest thing to pub/sub, but it's in-process and non-durable.
For Spring Boot the "wait for event" saga steps become genuine Kafka consumers driving a persisted order
state machine (e.g. Spring State Machine, or a hand-rolled order-status table + `@KafkaListener`):

```
Topics (event-carried state transfer, one event type per topic):
  payment.authorization.requested / .succeeded / .failed
  payment.capture.requested / .succeeded / .failed
  payment.refund.requested / .succeeded / .failed
  payment.webhook.received            (raw gateway webhook, land-then-process pattern)
  order.placed / order.split / order.fulfilment-requested
  fulfilment.warehouse.dispatched / .picked / .packed / .shipped / .delivered
  fulfilment.warehouse.cancelled
  return.initiated / .approved / .refund-requested
```
Each consumer must be **idempotent** (the DTNA `DtPayWebhookIdempotencyDao.recordIfAbsent(key)` pattern
generalizes directly to a Kafka consumer doing an upsert-with-unique-constraint on `(topic, eventId)` before
processing, or using Kafka's own exactly-once semantics + a dedup table for at-least-once mode). The
`splitOrder` step (currently `SplitByWarehouse`/`SplitByDeliveryMode`/etc. strategies) becomes a
fan-out-on-publish: one `order.placed` event triggers N `fulfilment.warehouse.dispatched` events, one per
consignment/warehouse — the split *strategy* itself (pluggable, chosen by store/config) is still a clean
reusable interface.

### 3.3 Resilience wrapper pattern → resilience4j + Spring Boot

Direct lift: replace `resilience4yService.protectCallable(profileName, callable)` call-site wrapping with
either (a) declarative `@CircuitBreaker(name="razorpayRest")` / `@Retry` / `@RateLimiter` /
`@Bulkhead` annotations from `resilience4j-spring-boot3` on the outbound adapter methods, or (b)
programmatic `Decorators.ofCallable(...).withCircuitBreaker(...).withRetry(...).decorate()` for cases
needing dynamic profile selection (multi-gateway routing needs this, since the profile name is
runtime-resolved from merchant config today). Config moves from hybris properties
(`resilience4y.<profile>.circuitbreaker.*`) to `application.yml`
(`resilience4j.circuitbreaker.instances.<profile>.*`) — same shape, different file. The `ConfigBridge`
hot-reload behavior (`ProtectionConfiguredEvent`) has a Spring Boot analogue via
`@RefreshScope`/Spring Cloud Config, or is simply dropped in favor of redeploy-to-change (acceptable
tradeoff for a rebuild).

### 3.4 Caching model → Redis

`facadecache`'s method-level decorator maps to Spring Cache `@Cacheable`/`@CacheEvict` backed by
`RedisCacheManager`. The one piece to explicitly re-architect rather than blindly port: **single-flight
locking** (`CacheHelperLockingStrategy`) — Spring Cache alone doesn't provide distributed stampede
protection, so either use `@Cacheable(sync = true)` (JVM-local only, fine for a single instance) or add
`Redisson`'s `RLock` around the cache-miss load path for multi-instance stampede protection (relevant for
hot product/catalog pages under a flash-sale traffic spike, which is a realistic fashion-retail scenario
DTNA never had to worry about). The DB-backed i18n override (`esdbmessages*`) is a separate, much smaller
concern — if the fashion platform needs business-user-editable UI copy without redeploy, a
`MessageSource` backed by a Postgres table + Redis cache-aside (same shape, swap EhCache/regioncache for
Redis) is a fine lightweight port; it is not a messaging concern despite the name.

### 3.5 Generic outbound integration adapter pattern (payment gateways, shipping carriers, etc.)

Generalizing `BaseRestService` + per-operation `RequestConverter` + resilience wrapping + `LegalEntityConfig`-style
multi-tenant credential resolution into one reusable shape for **any** outbound partner integration
(payment gateway, shipping carrier/logistics aggregator like Shiprocket/Delhivery, SMS/WhatsApp provider,
tax engine, fraud-screening service):

```
interface OutboundAdapter<Req, Res> {
    Res call(Req request, PartnerConfig config);   // PartnerConfig resolved per store/seller/country
}

AbstractResilientRestAdapter<Req, Res> implements OutboundAdapter<Req, Res> {
    // wraps call() in resilience4j (circuit breaker + retry + rate limiter + bulkhead),
    // structured logging with PII/secret redaction (mirrors obfuscateAccessToken/obfuscateTransientToken),
    // per-partner-and-operation Micrometer timer/counter
}

PartnerConfigResolver { PartnerConfig resolve(storeId, sellerId, country, capability); }
// mirrors MerchantPaymentConfigurationResolver's chain-of-resolution:
// site-specific → seller-specific → country/legal-entity-specific → platform-default
```
This single adapter shape covers: payment gateway calls (today: isvpayment/dtpayservices), shipping-label
/tracking calls to carrier APIs, SMS/email/WhatsApp notification providers, and any third-party tax or
fraud service — all currently reinvented per-integration in the DTNA codebase (isvpayment's `BaseRestService`,
dtpayservices' `BaseRestService`/`BaseSolutionsRestService`, and daimlerintegration's various REST/SOAP
clients each independently rebuild variants of this same wrapper).

---

## 4. Classification Table

| Component | Classification | Reasoning |
|---|---|---|
| Payment transaction/entry ledger model (`IsvPaymentTransaction(Entry)`, append-only, `properties` string-map escape hatch) | **KEEP-as-pattern** | Gateway-agnostic, directly reusable data-model shape for any Spring Boot payment ledger |
| Per-{method × operation} request-converter/strategy matrix (`AuthorizationRequestConverter`, `RefundStrategy`, etc.) | **KEEP-as-pattern** | Clean strategy pattern; becomes a Spring bean registry keyed by (gatewayId, operation) |
| `BaseRestService` resilience-wrapped REST template + PII/token log redaction | **KEEP-as-pattern** | Directly portable to a generic `AbstractResilientRestAdapter` |
| Multi-merchant/site/currency config resolver chain (`PaymentConfigurationResolver` hierarchy) | **KEEP-as-pattern → TRANSFORM** | Concept (multi-store credential resolution) is exactly what a multi-store fashion platform needs; concrete hybris classes must be rewritten as Spring `@ConfigurationProperties` + DB-backed resolver |
| Flex Microform client-tokenization + JWT/public-key verification | **KEEP-as-pattern** | PCI SAQ-A tokenization pattern is gateway-agnostic (Razorpay/Stripe/PayU all support similar client-side tokenization) |
| SOP/HOP hosted-page redirect flow + return-URL reconciliation controller | **KEEP-as-pattern** | Standard redirect-checkout pattern, needed for any hosted-checkout gateway integration in India (Razorpay, PayU, Cashfree) |
| `dtpayservices` marketplace distribution/commission model (`LegalEntityConfig`, `DtPayDistributionCalculationService`) | **KEEP-as-pattern** | If the fashion platform is a multi-seller marketplace, this split-payment/commission model is close to what's needed (adapt to Indian marketplace payment aggregator rules, e.g. RBI PA/PG guidelines) |
| Webhook idempotency (`DtPayWebhookIdempotencyDao.recordIfAbsent`) | **KEEP-as-pattern** | Directly reusable for Kafka-consumer/webhook dedup |
| `resilience4y` (CircuitBreaker/Bulkhead/RateLimiter/Retry/TimeLimiter config bridge) | **REPLACE** | Replace with native `resilience4j-spring-boot3` starter — same library, remove the hybris config-bridge indirection entirely |
| `facadecache` (EhCache facade-result caching, single-flight locking) | **REPLACE** | Replace with Spring Cache + `RedisCacheManager`; port the single-flight idea via Redisson `RLock` or `@Cacheable(sync=true)` |
| Fulfilment process engine (`isvfulfilmentprocess` order/consignment/return sagas, `PaymentOperationStrategy`, `SplitBy*` strategies, `Warehouse2ProcessAdapter`) | **TRANSFORM** | The saga *shape* (state machine with wait-for-external-event steps, pluggable split/payment-operation strategies, WMS adapter seam) is highly reusable; the hybris Process Engine XML must become Spring State Machine or an event-driven saga over Kafka |
| `daimlerfulfilmentprocess` (DTNA-flavored duplicate process definitions, v02–v08) | **DROP** | Superseded in concept by `isvfulfilmentprocess`'s cleaner version; the DTNA order-model specifics have no fashion-retail counterpart |
| `esdbmessagesservices/backoffice/addon` (DB-backed i18n override) | **TRANSFORM (low priority) / DROP** | Not a messaging pattern despite the name; if business-editable UI copy is a real requirement, reimplement as a small Postgres+Redis-cached `MessageSource`, otherwise drop in favor of standard Spring i18n `.properties` bundles |
| `daimlerpunchoutaddon` (cXML punchout) | **DROP** | No punchout use case in B2C/marketplace fashion retail; documented above for pattern understanding only |
| `daimler/daimlerintegration` (CBFC/SAP order feed, closed-loop SOAP, PRISM VIN, AEM DAM, Azure batch upload, hot-folder EDI) | **DROP (content) / TRANSFORM (shape)** | All DTNA-specific integration targets are irrelevant; but the *shape* — outbound populator chain converting domain order → external ERP payload, hot-folder file-drop as a fallback integration channel, custom cache-key strategies — is a fine template for e.g. a WMS/ERP order-feed integration in the new platform |
| `commerce-db-sync` (commercedbsync/hac/test) | **DROP** | Pure hybris-to-hybris/cloud DB replication tooling; N/A once the platform is Spring Boot + Flyway/Liquibase-managed Postgres from day one |
| Legacy Hystrix wrapper (`AbstractTenantAwareHystrixCommand`) still present in `isvpayment` | **DEPRECATE (in source) / DROP (in target)** | Confirms an incomplete Hystrix→Resilience4j migration in the source system itself; do not carry Hystrix forward — Resilience4j is the only resilience library needed |
| `isvpaymentautomation` (Cucumber/Selenium test automation for payment addons) | **DROP** | Test tooling tied to the old JSP/accelerator storefront; a new test suite will be written against the Spring Boot APIs |
| `isvpaymentsampledata` | **DROP** | ImpEx fixture data specific to the DTNA merchant/profile setup; new seed data will be written for the fashion platform's gateways |

---

## 5. Open Questions for the Architect

1. **Marketplace vs. single-seller**: is the target fashion platform a true multi-seller marketplace (in
   which case `dtpayservices`' distribution/commission/legal-entity model is directly relevant and worth
   detailed follow-up) or a single-merchant multi-brand storefront (in which case the simpler `isvpayment`
   authorize/capture/refund shape is sufficient and the marketplace-splitting logic can be dropped)?
2. **Which India payment gateway(s)** are targeted (Razorpay, PayU, Cashfree, CCAvenue, PhonePe, or a PA
   aggregator)? This determines whether the redirect/hosted-page pattern, the client-tokenization/Flex
   pattern, or both need to be implemented, and shapes the `OutboundAdapter`/`PartnerConfigResolver`
   contract's exact fields (RBI PA/PG compliance may require storing tokens differently than Cybersource's
   model does).
3. **Saga durability requirement**: does the fulfilment saga need to survive process restarts / span days
   (e.g., "wait for warehouse pickup confirmation" could take 24–48h)? If so, a persisted state machine
   (Spring State Machine + DB-backed state, or an orchestrator like Temporal/Camunda) is a better fit than
   a purely in-memory Kafka-consumer-driven state transition, mirroring what the hybris Process Engine
   already provided "for free."
4. **Webhook volume and exactly-once requirements**: is the `recordIfAbsent` DB-dedup pattern sufficient,
   or does webhook volume justify Kafka's own idempotent-producer/transactional-consumer guarantees instead
   of (or in addition to) a Postgres unique-constraint dedup table?
5. **Business-editable UI copy**: is the `esdbmessages*` capability (non-technical staff editing storefront
   text without a deploy) an actual requirement for the new platform, or can it be dropped in favor of
   standard translation files managed through the normal release process?
6. **Split-shipment/multi-warehouse fulfilment**: does the fashion platform need order-splitting across
   multiple warehouses/3PLs per order (as DTNA's `SplitByWarehouse`/`SplitByPoS` strategies support), or is
   a simpler single-warehouse-per-order model acceptable for v1? This affects how much of the
   `isvfulfilmentprocess` split-strategy abstraction is worth carrying forward immediately vs. deferring.
7. **Resilience profile granularity**: should circuit-breaker/retry profiles be defined per-gateway
   (coarse, as in the source system) or per-operation-per-gateway (finer, e.g. separate profiles for
   `authorize` vs `refund` since their failure/retry semantics differ — refunds should generally NOT be
   blindly retried without idempotency keys)?
