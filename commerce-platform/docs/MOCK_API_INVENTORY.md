# Mock API Inventory

Endpoint-by-endpoint contracts for `commerceapimocks`. Each mirrors a contract the
platform's adapter **already speaks** — these are transcribed from the adapters in
`payment` and `sales`, not invented.

Base URL: `http://{host}:9090/mock` (port `commerce.mocks.port`, default `9090`).

Every endpoint honours the scenario-selection rules in
`COMMERCE_API_MOCK_ARCHITECTURE.md` §6: `X-Mock-Scenario` header → control-plane
override → deterministic input rule → success.

---

## 1. Razorpay — `/mock/razorpay/v1`

Adapter: `RazorpayGateway`. Auth: HTTP Basic (accepted, never validated).
Content type: JSON.

### `POST /orders`
Called by `authorize`.

Request (as the adapter sends it):
```json
{ "amount": 150000, "currency": "INR", "receipt": "<orderId>", "payment_capture": 0 }
```

Success `200`:
```json
{ "id": "order_MOCK000001", "amount": 150000, "currency": "INR", "status": "created" }
```

The adapter maps this to `GatewayResult.pending(...)` with `razorpayOrderId`,
`amountPaise` and `currency` in `properties` — Razorpay authorises in the customer's
browser, so `REVIEW` is the correct success outcome here, not `ACCEPT`.

Error `400` (business decline):
```json
{ "error": { "code": "BAD_REQUEST_ERROR", "description": "Insufficient funds" } }
```
The adapter reads `error.code` / `error.description`; a 4xx becomes `DECLINE`, a 5xx
becomes `ERROR`.

### `POST /payments/{paymentId}/capture`
Request: `{ "amount": 150000, "currency": "INR" }` → Success `200`:
`{ "id": "pay_MOCK000001", "status": "captured" }`

### `POST /payments/{paymentId}/refund`
Request: `{ "amount": 50000 }` → Success `200`:
`{ "id": "rfnd_MOCK000001", "status": "processed" }`

### Deterministic rules (amount in paise, matching `StubPaymentGateway`'s convention)
| Trailing paise | Outcome |
|---|---|
| `13` | `400` decline, `insufficient_funds` |
| `99` | `200` created but callback never fires (abandoned checkout) |
| `77` | `500` |
| anything else | success |

---

## 2. Stripe — `/mock/stripe/v1`

Adapter: `StripeGateway`. Auth: Bearer (accepted, never validated).
Content type: **`application/x-www-form-urlencoded`** — Stripe's real encoding, and
what the adapter sends. A mock accepting only JSON here would not exercise the
adapter's encoding at all.

`Idempotency-Key` header **must** be honoured: the same key replays the first
response.

### `POST /payment_intents`
Form: `amount=150000&currency=inr&capture_method=manual&metadata[orderId]=…`

Success `200`:
```json
{ "id": "pi_MOCK0001", "status": "requires_capture", "amount": 150000,
  "currency": "inr", "client_secret": "pi_MOCK0001_secret_mock" }
```

### `POST /payment_intents/{id}/capture` → `{ "id": "pi_MOCK0001", "status": "succeeded" }`
### `POST /payment_intents/{id}/cancel` → `{ "id": "pi_MOCK0001", "status": "canceled" }`
### `POST /refunds` → `{ "id": "re_MOCK0001", "status": "succeeded" }`

Error `402` (Stripe's card-declined status):
```json
{ "error": { "type": "card_error", "code": "card_declined",
             "message": "Your card was declined." } }
```

---

## 3. 3PL logistics — `/mock/logistics/v1`

Adapter: `ThirdPartyLogisticsDispatcher`. Auth: `X-Partner-Credential-Ref` header.
**This contract already exists** in `DispatchSimulatorController` and moves across
unchanged.

### `POST /shipments`
```json
{ "reference": "CN-1001-1", "orderNumber": "1001", "warehouseCode": "KOL-DC",
  "idempotencyKey": "dispatch:CN-1001-1",
  "shipTo": { "name": "…", "phone": "…", "line1": "…", "line2": null,
              "city": "…", "state": "19", "postalCode": "700016", "country": "IN" },
  "lines": [ { "sku": "KURTA-001-M", "description": "Navy Kurta", "quantity": 2 } ] }
```

Success `200` — books **and labels** in one call, because a 3PL holds stock we
already own:
```json
{ "status": "ACCEPTED", "shipmentId": "3PL-abc123",
  "carrier": "SimuEx Logistics", "awb": "AWB77X" }
```

Refusal `200` with a refusal body (the adapter maps `status:REJECTED` → `REJECTED`):
```json
{ "status": "REJECTED", "reasonCode": "unserviceable_pincode",
  "reason": "No 3PL service to pincode 700099" }
```

### `POST /shipments/prepare`
Two-phase dispatch — pick and pack without releasing. Same request; success returns
a shipment id and **no carrier or AWB**, which the adapter maps to
`ACCEPTED_PENDING`:
```json
{ "status": "ACCEPTED", "shipmentId": "3PL-PREP-abc123" }
```

### Deterministic rules (destination postcode)
| Postcode ends | Outcome |
|---|---|
| `99` | `REJECTED`, `unserviceable_pincode` |
| `88` | `500` |
| anything else | accepted |

---

## 4. Drop-ship vendor — `/mock/vendor/v1`

Adapter: `DropShipVendorDispatcher`. Also already implemented in the simulator.

### `POST /orders`
A purchase order against stock we never own — note `purchaseOrderReference`, and
that `shipTo` is the **customer**, which is what makes it drop-shipping:
```json
{ "purchaseOrderReference": "CN-1001-1", "orderNumber": "1001",
  "idempotencyKey": "dispatch:CN-1001-1", "shipTo": { … }, "lines": [ … ] }
```

Success `200` — acknowledged, **not yet labelled** (the normal case; the adapter maps
a missing `trackingId` to `ACCEPTED_PENDING`, and tracking follows by callback):
```json
{ "status": "ACCEPTED", "vendorOrderId": "VND-xyz789" }
```

Success with immediate label (`ACCEPTED`):
```json
{ "status": "ACCEPTED", "vendorOrderId": "VND-xyz789",
  "carrier": "VendorShip Direct", "trackingId": "VS9981" }
```

Refusal — a normal business outcome, since the vendor is the only authority on its
own stock:
```json
{ "status": "REJECTED", "reasonCode": "out_of_stock",
  "reason": "Vendor cannot fill this order" }
```

### Deterministic rules
| Postcode ends | Outcome |
|---|---|
| `99` | `REJECTED`, `out_of_stock` |
| `01` | accepted **with** tracking inline |
| anything else | accepted, tracking to follow by callback |

---

## 5. Notification — `/mock/notification/v1`

No real provider is contracted; `NotificationSender` currently has only
`LoggingNotificationSender`. This contract is therefore **proposed**, not
transcribed — it is the one place the mock precedes the real integration, and it
should be revisited when a provider is chosen.

### `POST /messages`
```json
{ "channel": "EMAIL", "to": "customer@example.com",
  "template": "ORDER_CONFIRMATION", "params": { "orderNumber": "1001" } }
```
Success `202`: `{ "messageId": "msg_MOCK0001", "status": "QUEUED" }`

Delivery is then reported by callback (§7), which is what makes bounce and
delivery-receipt handling reachable at all.

| Recipient rule | Outcome |
|---|---|
| ends `@bounce.test` | queued, then a `bounced` callback |
| ends `@fail.test` | `422`, `invalid_recipient` |
| anything else | queued, then `delivered` |

---

## 6. Control plane — `/mock/_control`

Not a provider API. Requires the shared token (`COMMERCE_API_MOCK_ARCHITECTURE.md` §9.4).

| Endpoint | Purpose |
|---|---|
| `GET /scenarios` | current pinned scenario per provider |
| `POST /scenarios` | pin one, e.g. `{ "provider": "razorpay", "scenario": "http_5xx" }` |
| `DELETE /scenarios/{provider}` | clear |
| `POST /callbacks` | fire a callback into the platform now |
| `GET /requests` | recent received requests, for assertions |

### `POST /callbacks`
```json
{ "callback": "fulfilment.delivered", "payload": { "consignmentCode": "CN-1001-1" } }
```

Supported callbacks, matching the platform's inbound routes:

| Name | Posts to |
|---|---|
| `payments.razorpay.authorized` | `/webhooks/payments/razorpay` (HMAC-signed) |
| `fulfilment.shipped` | `/webhooks/fulfilment/shipped` |
| `fulfilment.delivered` | `/webhooks/fulfilment/delivered` |
| `fulfilment.partial` | `/webhooks/fulfilment/partial` |
| `fulfilment.cancelled` | `/webhooks/fulfilment/cancelled` |
| `notification.delivered` / `.bounced` | (new inbound route, Phase 6) |

---

## 7. Fixtures

`src/main/resources/mock-data/{provider}/{scenario}.json`, loaded by
`MockFixtureLoader` with placeholder substitution (`{{shipmentId}}`,
`{{timestamp}}`) so ids vary per call while the shape stays pinned.

Editing a fixture must not need a rebuild in a lower environment: load from the
classpath by default, with an optional `commerce.mocks.fixture-dir` override read
from disk.

**Fixtures are synthetic.** No captured production payloads, no real card, UPI or
PAN values — see `COMMERCE_API_MOCK_ARCHITECTURE.md` §9.6.
