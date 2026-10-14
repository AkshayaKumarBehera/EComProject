# Staff single sign-on (Okta)

Back-office staff can sign in through **Okta** instead of typing a password. It is an
**addition**: email-and-password sign-in is unchanged and stays available, always,
including when Okta is down or misconfigured.

It uses standard OpenID Connect (authorization-code flow with PKCE), so the same
adapter will serve Auth0 for customers, or Google or Azure AD, when those are added.
Customer sign-in through Auth0 is not built yet.

## How it behaves

- The login page shows **Sign in with Okta** beside the password form, only when Okta is
  switched on.
- **Okta never creates an operator.** Okta vouches for who someone *is*, not whether they
  may change prices. An administrator sets staff up first (Backoffice → Employee), with
  their roles, exactly as for password users. Someone Okta signs in but who has no account
  here is refused.
- **Roles are managed here, not in Okta.** There is no group-to-role mapping.
- **The first Okta sign-in links the two.** It matches the operator by the email Okta
  reports, and only if Okta says that email is verified. From then on the operator is
  matched by Okta's stable user id (the "subject"), **not** by email. So an email changed
  or recycled at Okta cannot hand someone else this operator's account.
- An operator already linked to one Okta user is refused if a *different* Okta user claims
  their email. An administrator unlinks them (below) to fix it.
- A suspended operator cannot sign in this way either, and suspending someone ends their
  sessions as before.
- The session after an Okta sign-in is the same one a password sign-in gives: same token,
  roles, refresh and sign-out.

## Setting it up

### 1. In Okta

Create an **OIDC – Web Application** (Admin Console → Applications → Create App
Integration). Labels vary between Okta versions, so check each against yours:

| Setting | Value |
|---|---|
| Grant type | **Authorization Code** |
| Sign-in redirect URI | `<COMMERCE_PUBLIC_BASE_URL>/staff/auth/sso/okta/callback`, exactly |
| Require PKCE as additional verification | **on** |
| Client authentication | client secret (Okta's default; the platform uses HTTP Basic) |
| Assignments | the people or groups who should be able to use it |

Note the **Client ID**, the **Client secret**, and the authorization server's **Issuer**,
shown under Security → API → Authorization Servers (for example
`https://acme.okta.com/oauth2/default`). The issuer must be used exactly as shown, with no
trailing slash added or removed: it is compared character for character with every ID token.

### 2. In the platform

```bash
COMMERCE_OKTA_ENABLED=true
COMMERCE_OKTA_ISSUER=https://acme.okta.com/oauth2/default
COMMERCE_OKTA_CLIENT_ID=0oa...
COMMERCE_OKTA_CLIENT_SECRET=...            # from a secret manager, never a file
COMMERCE_PUBLIC_BASE_URL=https://admin.example.com
```

`COMMERCE_PUBLIC_BASE_URL` is the address the browser reaches this API from. It is where
Okta sends people back to, and it is **configured, never taken from the request**, because
a `Host` header is the caller's to choose. It must be `https`, except `localhost` for
development. Optional: `COMMERCE_BACKOFFICE_URL` (default `<public base>/backoffice`),
`COMMERCE_OKTA_SCOPES` (default `openid email profile`), `COMMERCE_OKTA_TOKEN_AUTH`
(`basic`, the default, or `post`).

The switch lives with the other integration switches in
[`3p-integration.yml`](../backend/3PIntegration/src/main/resources/3p-integration.yml). With
it on, the app **refuses to start** unless the issuer, client id and secret are set and the
public base URL is usable: a half-configured sign-in should fail at boot, not at an
operator's first attempt. Startup logs list Okta as ON or OFF.

### 3. For development

Use a free Okta developer tenant, with `COMMERCE_PUBLIC_BASE_URL=http://localhost:4300`
(the Backoffice dev server proxies `/staff` to the backend) and the redirect URI
`http://localhost:4300/staff/auth/sso/okta/callback`. Or simply leave it off: password
sign-in is always there.

## What goes wrong, and what the operator sees

The Backoffice shows a message and a way back to the password form for each of these:

| Reason | Meaning |
|---|---|
| `provider_denied` | the person declined, or Okta refused |
| `session_expired` | the sign-in took over ten minutes, was already used, or came from a different browser |
| `email_not_verified` | Okta has not verified the email address |
| `not_provisioned` | signed in at Okta, but no active operator account exists here |
| `identity_mismatch` | this operator is already linked to a different Okta user |
| `provider_unavailable` | Okta could not be reached, or refused our client settings |

A refused client secret is reported as **unavailable**, not as a failed sign-in: it is our
configuration that is wrong, not the person's.

### Seeing and unlinking an operator's Okta link (administrators)

```bash
GET    /staff/operators/{id}/sso            # which providers they are linked to
DELETE /staff/operators/{id}/sso/okta       # unlink; also ends their sessions
```

After an unlink, the next Okta sign-in links whichever Okta user matches their email.
Until then they can still use their password. Both are recorded in the audit trail.

## The flow, and why each step is there

```
Backoffice ──GET /staff/auth/sso/okta/start──▶ platform
   platform stores {state, nonce, PKCE verifier}, sets a cookie binding THIS browser
Backoffice ◀── 302 to Okta (code_challenge = S256(verifier), state, nonce)
Okta       authenticates the person (password, MFA…)
Okta ──▶ GET /staff/auth/sso/okta/callback?code&state ──▶ platform
   checks state (single use) and the cookie, redeems the code with the verifier,
   verifies the ID token, finds the operator, issues a one-time ticket
Backoffice ◀── 302 /backoffice/sso/complete#ticket=…
Backoffice ──POST /staff/auth/sso/exchange {ticket}──▶ platform ──▶ a normal session
```

- **PKCE:** the verifier never leaves the platform; only its hash goes out. A stolen
  authorization code is useless without it.
- **State and a browser cookie:** the cookie (`HttpOnly`, `SameSite=Lax`, scoped to
  `/staff/auth/sso`, `Secure` on https) ties the sign-in to the browser that began it, so
  someone cannot feed a victim's browser a callback for a sign-in the victim never started.
  A callback from the wrong browser is refused *without* using up the real attempt.
- **Each step is single-use and short-lived:** the state works once, the callback works
  once, and the ticket works once, for 60 seconds.
- **No token is ever in a URL.** The browser gets an opaque ticket in the *fragment* (never
  sent to a server or logged) and trades it for a session over a POST. The Backoffice removes
  the fragment from the address bar as soon as it reads it.
- **The ID token is verified here, not trusted to a default.** RS256 only (so `none`, and
  the "sign it with the public key" forgery, are refused); the key comes from Okta's
  published key set by key id; issuer, audience, expiry and the nonce must all be right.
- **Discovery cannot redirect us.** The endpoints Okta's configuration names must be https
  and on the issuer's own host.
- **Redeeming the code is never retried.** It works once, and a retry after a lost answer
  would be refused as a replay.
- Nothing sensitive is logged: not the code, an ID token, the client secret or a response
  body. States, tickets and the browser cookie are stored as hashes.

## Not built yet

- **Auth0 for customers.** The generic adapter is ready for it; the customer side needs
  decisions about phone numbers (customers are keyed by verified phone, an Auth0 login
  gives an email) and about linking to existing accounts.
- **Group-to-role mapping,** if you later want Okta groups to grant roles.
- **A page in the Backoffice** to see or unlink an operator's link. Today that is the API above.
- **Sign-out at Okta** (single logout). Signing out of the Backoffice ends the Backoffice
  session only.
