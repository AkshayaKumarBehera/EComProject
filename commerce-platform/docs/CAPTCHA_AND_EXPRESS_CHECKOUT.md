# Captcha at registration, and express checkout

Two store-level options, both switched on per store in the Backoffice:
**Base Store → pick the store → Configuration tab**.

| Checkbox | What it does |
|---|---|
| **CAPTCHA check enabled** | Sign-up asks the shopper to solve a captcha before a one-time code is sent. |
| **Express checkout enabled** | A signed-in customer with default shipping and billing addresses can skip the address step. |

Both are off by default. Each is a *store* decision. The captcha *provider* is a
*deployment* decision, made in `3p-integration.yml`.

## Captcha

### Turning it on

1. **Choose a provider for the deployment** (once, by whoever runs it):

   ```bash
   COMMERCE_CAPTCHA_PROVIDER=turnstile        # recaptcha | hcaptcha | turnstile | none (default)
   COMMERCE_CAPTCHA_SITE_KEY=...              # public: the widget is drawn with it
   COMMERCE_CAPTCHA_SECRET_KEY=...            # private: from a secret manager, never a file
   ```

   The provider setting lives in
   [`3p-integration.yml`](../backend/3PIntegration/src/main/resources/3p-integration.yml),
   with the other integration switches. Naming a provider without both keys stops
   startup.
2. **Tick "CAPTCHA check enabled"** on each store that should require it. Under the
   checkbox, the Configuration tab says which provider is active, or warns that
   none is configured.

Supported: reCAPTCHA v2 (checkbox), hCaptcha and Cloudflare Turnstile. reCAPTCHA v3
returns a score rather than pass/fail and needs a threshold decision the platform
has not made.

### What it protects

`POST /auth/register/otp` is what a captcha stands in front of: sending the SMS is
the cost an automated run inflicts. The sign-up page loads the provider's widget only when
`GET /auth/captcha` says this store requires one, and sends the solved token with the
phone number. Everything after that (the code, the details) is unchanged.

### It fails closed

| Situation | Result |
|---|---|
| Store's flag off | No captcha, no widget, request unchanged |
| No token | 400 `captcha.required`; no SMS |
| Wrong or expired token | 400 `captcha.failed`; no SMS |
| Provider unreachable, or refuses our keys | 503 `captcha.unavailable`; no SMS |
| Flag on, but the deployment has **no provider** | 503 `captcha.not_configured`; registration at that store is refused |
| Request names no store | 400; the check cannot be skipped by leaving the store out |

A captcha that opens whenever its provider is down protects nothing, so none of these
let the request through. The last row is the one to watch: ticking the box before a
provider exists locks that store's sign-ups, which is why the Configuration tab warns
about it.

### Details worth knowing

- **Tokens are single-use.** The verification call is never retried: a retry after a
  lost answer would be told the token is a duplicate and reject a real person. The
  sign-up page draws a fresh challenge after every attempt.
- **A refused secret is reported as unavailable, not as a failed captcha.** Telling every
  real customer they are a bot because *our* key is wrong would go unnoticed.
- **Nothing sensitive is logged:** not the token, not the secret.
- Each provider has its own `external-apis.integrations.captcha-<provider>` entry for its
  endpoint, and its own circuit breaker.

### Development and testing

Captcha providers have no mock. Each publishes **test keys that always pass** (and some
that always fail). Use those outside production, from the provider's own documentation.
For example, Cloudflare's dummy Turnstile pair always passes:

```bash
COMMERCE_CAPTCHA_PROVIDER=turnstile
COMMERCE_CAPTCHA_SITE_KEY=1x00000000000000000000AA
COMMERCE_CAPTCHA_SECRET_KEY=1x0000000000000000000000000000000AA
```

## Express checkout

### What it does

For a signed-in customer, express checkout replaces the **address step** with the
customer's **default shipping** and **default billing** addresses from their address book.
The shopper still chooses how to pay, and pays. Nothing in express checkout moves money.

It appears in two places, only when the server says it is available:

- an **Express checkout** button on the shopping bag, which goes straight to payment;
- an **Express checkout** card at the top of the address step, showing which addresses
  will be used, above the ordinary form for anyone who wants a different one.

### When it is offered

All of these must hold. Each failure has its own reason, so the page can say what to do:

| Reason | Meaning | Shopper sees |
|---|---|---|
| `NOT_ENABLED` | the store has it off | nothing |
| `SIGN_IN_REQUIRED` | a guest has no address book | nothing |
| `NO_DEFAULT_SHIPPING` | no default shipping address | "Set a default shipping and billing address in your account…" |
| `NO_DEFAULT_BILLING` | no default billing address | "Set a default billing address in your account…" |
| `COUNTRY_MISMATCH` | default shipping address is in another country than the bag | an explanation |

Defaults are set under **My account → My addresses**, with "Make this my default shipping
address" and "Make this my default billing address" on each address. The first address a
customer saves becomes both defaults, so most customers already have them.

### The browser never chooses the address

`GET /storefront/v1/checkout/express` returns the offer; `POST
/storefront/v1/checkout/express/orders` takes **only the cart id**. The server reads
the signed-in customer's own default addresses and places the order through the same
service as ordinary checkout, so every ordinary rule still applies (address format,
the cart-country check, stock, tax, the cash-on-delivery cap). An address sent in the
request is ignored; a customer cannot ship to, or bill, an address outside their own book.

If express stops being possible between the offer and the order (a default address
changed, the country moved), checkout falls back to the ordinary address step with a message
rather than leaving the customer stuck.

### Billing address on the order

Orders now record the billing address they were placed with, as a snapshot like the
shipping address, so editing or deleting an address-book entry later does not rewrite
what an invoice was raised against. It is empty for orders placed the ordinary way:
nothing is invented by copying the shipping address. It is returned as `billing` on the
order.

An Indian default address needs its state recognised (the address book stores the printed
name; tax needs the GST code). If it is not, the order is refused with a request to fix
the address, rather than guessing the code and splitting the tax the wrong way.

### Landmarks

The order has no landmark field, so a saved address's landmark is appended to
address line 2. A courier often finds a house by it.
