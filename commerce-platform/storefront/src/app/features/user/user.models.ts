/** Mirrors the backend's AuthTokens. */
export interface AuthTokens {
  readonly customerId: string;
  readonly accessToken: string;
  readonly expiresInSeconds: number;
  readonly refreshToken: string;
}

/** Mirrors the backend's CustomerProfile. */
export interface CustomerProfile {
  readonly id: string;
  readonly email: string;
  readonly phone: string | null;
  readonly firstName: string | null;
  readonly lastName: string | null;
  readonly phoneVerified: boolean;
  readonly emailVerified: boolean;
  readonly hasPassword: boolean;
  readonly preferredLocale: string | null;
}

/** Mirrors the backend's AddressView. */
export interface Address {
  readonly id: string;
  readonly label: string | null;
  readonly recipientName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2: string | null;
  readonly landmark: string | null;
  readonly city: string;
  readonly state: string;
  readonly postalCode: string;
  readonly country: string;
  readonly defaultShipping: boolean;
  readonly defaultBilling: boolean;
}

/** What the address form submits. Mirrors the backend's AddressCommand. */
export interface AddressInput {
  readonly label: string | null;
  readonly recipientName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2: string | null;
  readonly landmark: string | null;
  readonly city: string;
  /** Outside India: the state, province or emirate — a code from the country's list. */
  readonly state: string;
  readonly postalCode: string;
  /** ISO country code; India when absent, as every client sent before it existed. */
  readonly country?: string;
}

/**
 * The captcha rule for this store, from `GET /auth/captcha`.
 *
 * `provider` is `recaptcha`, `hcaptcha` or `turnstile`; `siteKey` is the public
 * key the widget is drawn with. Both are null when `required` is false.
 */
export interface CaptchaChallenge {
  readonly required: boolean;
  readonly provider: string | null;
  readonly siteKey: string | null;
}
