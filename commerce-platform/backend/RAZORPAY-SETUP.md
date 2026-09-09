# Razorpay Integration — Setup

The adapter is built and tested. This is what you need to do to point it at your
test account.

**Do not send me your keys, and do not commit them.** A `key_secret` allows
refunds and payouts from the account it belongs to.

---

## 1. Supply the credentials from the environment

```bash
export COMMERCE_RAZORPAY_ENABLED=true
export COMMERCE_RAZORPAY_KEY_ID=rzp_test_xxxxxxxxxxxx      # Dashboard → Settings → API Keys
export COMMERCE_RAZORPAY_KEY_SECRET=xxxxxxxxxxxxxxxxxxxx   # shown once at generation
export COMMERCE_RAZORPAY_WEBHOOK_SECRET=xxxxxxxxxxxx       # you choose this when adding the webhook
```

Add to `app/src/main/resources/application.yml`:

```yaml
commerce:
  payment:
    razorpay:
      enabled: ${COMMERCE_RAZORPAY_ENABLED:false}
      key-id: ${COMMERCE_RAZORPAY_KEY_ID:}
      key-secret: ${COMMERCE_RAZORPAY_KEY_SECRET:}
      webhook-secret: ${COMMERCE_RAZORPAY_WEBHOOK_SECRET:}
      base-url: https://api.razorpay.com/v1
```

`enabled: false` is the default, and the stub gateway takes over — so a
deployment without credentials still works rather than failing at checkout.
When `enabled: true`, the application refuses to start unless all three values
are present. A half-configured deployment should fail loudly at boot, not
quietly at a customer's payment.

## 2. Register the webhook

Dashboard → Settings → Webhooks → Add New Webhook.

| Field | Value |
|---|---|
| Webhook URL | `https://<host>/webhooks/payments/razorpay` |
| Secret | the value you generated; must equal `COMMERCE_RAZORPAY_WEBHOOK_SECRET` |
| Alert Email | any address that is actually read |
| Active events | `payment.authorized`, `payment.captured`, `payment.failed` — those three only |

Generate the secret yourself and keep it: the dashboard does not show it again.

```bash
openssl rand -hex 32
```

### While there is no host yet

Point the webhook at a capture service rather than a dead placeholder:

1. Open <https://webhook.site> and copy the unique URL it gives you.
2. Use it as the Webhook URL, with the path appended for realism:
   `https://webhook.site/<your-uuid>/webhooks/payments/razorpay`
3. Set the real secret, tick the three events, save.
4. Run a test payment in Razorpay's test mode.

**This is worth more than waiting.** A capture service returns 200, so no failure
alerts, and it records the exact bytes Razorpay sends — headers included. Those
payloads are the one thing the test suite cannot supply, because it constructs
its own. Comparing a captured `payment.authorized` against what
`RazorpayWebhookService` parses is the cheapest possible way to find a wire-format
mismatch, and it can be done today.

Captured test payloads contain no secret and are safe to share. The
`X-Razorpay-Signature` header is a hash, not a credential.

Once the host exists, edit the same webhook and replace the URL. Nothing in the
application changes.

### For local testing

Razorpay cannot reach `localhost`, so tunnel it:

```bash
ngrok http 8080     # then use the https URL, plus /webhooks/payments/razorpay
```

On the free tier the subdomain changes on every restart, so the Webhook URL needs
updating each time — worth knowing before assuming the integration has broken.

Other event types are accepted, recorded and marked `IGNORED` rather than
rejected — so subscribing to more than the three above is harmless, and enabling
one later is a code change rather than a lost history.

## 3. Seed a merchant account

Payments will not run without one, by design — the store must resolve to the
account that will receive the settlement.

```sql
INSERT INTO legal_entity (code, legal_name, pan)
VALUES ('BRAND-A', 'Your Brand Retail Pvt Ltd', 'AAACI1195H');

INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
SELECT id, 'razorpay', 'rzp_test_xxxxxxxxxxxx' FROM legal_entity WHERE code = 'BRAND-A';

UPDATE store SET merchant_account_id =
  (SELECT id FROM merchant_account WHERE gateway = 'razorpay')
WHERE code = 'IN-WEB';
```

---

## How the flow actually works

**Razorpay does not authorise from the server, and the design reflects that.**
Most gateways let the server call `authorize` and get an answer. Razorpay does
not: the server creates an *order*, the customer authorises it in Checkout in
their browser, and the outcome arrives later by webhook.

```
1. POST /storefront/v1/orders          -> order placed, nothing paid
2. PaymentService.authorize(...)       -> creates a Razorpay order
                                          returns REVIEW + { razorpayOrderId, razorpayKeyId }
3. browser opens Checkout with those   -> customer pays
4. POST /webhooks/payments/razorpay    -> payment.authorized, signature verified
                                          ledger entry appended
                                          PaymentAuthorized published
5. outbox dispatcher                   -> fulfilment process -> CONFIRMED
```

Step 2 returns `REVIEW`, not `ACCEPT`. That is not a limitation being worked
around — it is where the money genuinely is at that moment. Reporting it as
accepted would ship goods nobody has paid for.

**The webhook is the fact; the browser callback is not.** Razorpay also returns a
signature to the browser after payment, and it is tempting to treat that as
confirmation because it arrives first. It is verified by
`RazorpaySignatures.isValidCheckout` and is fine for deciding what page to show
the customer — but the ledger moves only on the webhook. Trusting the browser
would let anyone who can post to the return URL mark an order paid.

## What is deliberately not supported

**Void.** Razorpay has no void operation; an uncaptured authorisation lapses on
its own schedule. `voidAuthorization` returns an explicit `ERROR` with
`void_unsupported` rather than reporting a release that never happened. Cancel
before capture by letting it lapse, or capture and refund.

## Verify the wire format against your account

The test suite never calls Razorpay, so it proves the ledger and the signatures
but says nothing about whether the request and response shapes this adapter
assumes are still correct. `verify-razorpay.sh` closes that gap with one real
call to your **test** account:

```bash
export COMMERCE_RAZORPAY_KEY_ID=rzp_test_...
export COMMERCE_RAZORPAY_KEY_SECRET=...
./verify-razorpay.sh
```

It creates a ₹1,500.99 order and checks the four fields the adapter actually
reads — the id prefix, the amount echoing back as 150099 paise, the currency and
the status. It refuses to run against a key that is not `rzp_test_`.

The script contains no secret and reads everything from the environment, so it
is safe to commit and safe to share.

## Credential handling

- Keys live in the environment for a test account, and in a secret manager for a
  live one. Nothing goes in the repository — `.gitignore` covers `.env` and
  local override files.
- **If a secret is ever pasted into a chat, ticket, or shared document, rotate
  it.** Dashboard → Settings → API Keys → Regenerate. Rotation is a minute's
  work; assuming a leaked secret is harmless is not a habit that survives contact
  with a live account.
- `key_id` is publishable — the browser needs it for Checkout. `key_secret` and
  the webhook secret are not, and neither ever reaches the client.

## Verification

192 tests pass, including 8 that drive the webhook path against the real ledger
and 10 unit tests over the parts that are pure functions.

| Property | Test |
|---|---|
| Amounts convert to paise, not rupees | `Paise` — ₹1,500 → 150000 |
| Sub-paise amounts are refused, not rounded | `sub_paise_is_rejected` |
| Signature is over the **raw** body | `raw_body_is_significant` |
| A tampered amount fails verification | `tampering_is_detected` |
| A missing signature fails closed | `missing_signature` |
| Comparison is constant-time | `MessageDigest.isEqual` |
| An unsigned callback lands nothing at all | `unsigned_callback_is_rejected` |
| A redelivered callback is a no-op | `redelivery_is_ignored` |
| A retry is deduplicated by `X-Razorpay-Event-Id` | `event_id_is_the_preferred_key` |
| A callback for someone else's order is ignored | `unknown_order_is_ignored` |
| Verified authorisation → ledger → order CONFIRMED | `authorization_drives_the_ledger_and_the_order` |

Removing the signature check fails three tests — the verification is real, not
decorative.

## Before going live

1. **Validate the request and response shapes against current Razorpay
   documentation.** They are the provider's to change, and this adapter was
   written against the documented v1 API rather than against your account.
2. **Move the secrets into a secret manager.** Environment variables are fine for
   a test account and not for a live one.
3. **Run a real end-to-end payment on the test account** — the tests deliberately
   never call Razorpay, so nothing here proves the wire format is right. This is
   the first thing to do once the keys are in place.
4. **Reconcile settlements per merchant account.** Each brand settles separately,
   so the reconciliation job iterates accounts rather than assuming one ledger.
