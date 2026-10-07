import { Injectable, inject, signal, computed } from '@angular/core';
import { UserApi } from './user.api';
import { AuthStore } from './auth.store';
import { CaptchaChallenge, CustomerProfile } from './user.models';

/** Where the sign-in flow currently is. Drives which panel the page shows. */
export type SignInStep = 'phone' | 'otp' | 'password';

/** Where the sign-up flow is: number, then code, then the details. */
export type SignUpStep = 'phone' | 'otp' | 'details';

/**
 * Session and sign-in state.
 *
 * <p>Holds the flow, not just the result: OTP sign-in is two requests with a
 * code in between, and the page needs to know which half it is in. Keeping that
 * here rather than in the component means the same flow can be reused by a
 * checkout sign-in step without lifting anything.
 */
@Injectable({ providedIn: 'root' })
export class UserStore {

  private readonly api = inject(UserApi);
  private readonly auth = inject(AuthStore);

  private readonly _step = signal<SignInStep>('phone');
  private readonly _phone = signal('');
  private readonly _busy = signal(false);
  private readonly _error = signal<string | null>(null);
  private readonly _profile = signal<CustomerProfile | null>(null);

  readonly step = this._step.asReadonly();
  readonly phone = this._phone.asReadonly();
  readonly busy = this._busy.asReadonly();
  readonly error = this._error.asReadonly();
  readonly profile = this._profile.asReadonly();
  readonly isSignedIn = this.auth.isSignedIn;
  readonly displayName = computed(() => this._profile()?.firstName ?? null);

  useOtp(): void { this._step.set('phone'); this._error.set(null); }

  // ------------------------------------------------------------- sign up

  private readonly _signUpStep = signal<SignUpStep>('phone');
  private readonly _verifiedOtp = signal('');

  readonly signUpStep = this._signUpStep.asReadonly();

  // -------------------------------------------------------------- captcha

  private readonly _captcha = signal<CaptchaChallenge | null>(null);
  private readonly _captchaToken = signal<string | null>(null);

  /** The challenge to draw, or null when this store asks for none. */
  readonly captcha = this._captcha.asReadonly();

  /**
   * Asks the server whether sign-up needs a captcha here. The answer is the
   * server's: the storefront never decides that for itself.
   *
   * <p>If the question cannot be answered the page says so — a store that does
   * require one would otherwise show a form that can only ever fail.
   */
  async loadCaptcha(): Promise<void> {
    try {
      const challenge = await this.api.captcha();
      this._captcha.set(challenge.required && challenge.provider && challenge.siteKey
        ? challenge : null);
    } catch {
      this._captcha.set(null);
      this._error.set('We could not load the sign-up check. Please refresh the page.');
    }
  }

  /** Called with a solved challenge, and with null when it expires or is reset. */
  setCaptchaToken(token: string | null): void {
    this._captchaToken.set(token);
    if (token) this._error.set(null);
  }

  /**
   * @return whether the code was sent. The page uses this to draw a fresh
   *         challenge after a failed attempt.
   */
  async sendRegistrationOtp(phone: string): Promise<boolean> {
    if (this._captcha() && !this._captchaToken()) {
      this._error.set('Please complete the captcha to continue.');
      return false;
    }
    const token = this._captchaToken();
    const sent = await this.run(async () => {
      await this.api.requestRegistrationOtp(phone, token);
      this._phone.set(phone);
      // Advances regardless: the endpoint is silent about whether the number is
      // already registered, and branching here would leak exactly that.
      this._signUpStep.set('otp');
    });
    // Single-use, so spent whatever the outcome: reusing it would only be refused.
    this._captchaToken.set(null);
    return sent;
  }

  /**
   * Holds the code and moves to the details step.
   *
   * <p>The code is not verified separately — registration consumes it in the
   * same call that creates the account, because an OTP is single-use and
   * checking it first would burn it before the details were submitted.
   */
  captureOtp(otp: string): void {
    this._verifiedOtp.set(otp);
    this._signUpStep.set('details');
    this._error.set(null);
  }

  async completeSignUp(input: { email: string; firstName: string; lastName: string }
  ): Promise<boolean> {
    return this.run(async () => {
      this.auth.signIn(await this.api.register({
        phone: this._phone(), otp: this._verifiedOtp(),
        email: input.email, firstName: input.firstName, lastName: input.lastName,
      }));
      await this.loadProfile();
    });
  }

  restartSignUp(): void {
    this._signUpStep.set('phone');
    this._verifiedOtp.set('');
    this._error.set(null);
  }
  usePassword(): void { this._step.set('password'); this._error.set(null); }

  async sendOtp(phone: string): Promise<void> {
    await this.run(async () => {
      await this.api.requestLoginOtp(phone);
      this._phone.set(phone);
      // Advances whether or not the number is registered — the endpoint is
      // deliberately silent about that, and branching here would leak it.
      this._step.set('otp');
    });
  }

  async verifyOtp(otp: string): Promise<boolean> {
    return this.run(async () => {
      this.auth.signIn(await this.api.loginWithOtp(this._phone(), otp));
      await this.loadProfile();
    });
  }

  async signInWithPassword(email: string, password: string): Promise<boolean> {
    return this.run(async () => {
      this.auth.signIn(await this.api.loginWithPassword(email, password));
      await this.loadProfile();
    });
  }

  async loadProfile(): Promise<void> {
    if (!this.auth.isSignedIn()) return;
    try {
      this._profile.set(await this.api.profile());
    } catch {
      // A profile that will not load is not a reason to appear signed out.
    }
  }

  async updateProfile(input: { firstName: string; lastName: string; email: string }
  ): Promise<boolean> {
    return this.run(async () => {
      this._profile.set(await this.api.updateProfile(input));
    });
  }

  /**
   * Sends a reset link to the address on file, rather than taking a current
   * password here — this account may have signed up with an OTP and never
   * set one, and "change" implies knowing one already.
   */
  async requestPasswordReset(): Promise<boolean> {
    const email = this._profile()?.email;
    if (!email) return false;
    return this.run(() => this.api.forgotPassword(email));
  }

  signOut(): void {
    this.auth.signOut();
    this._profile.set(null);
    this._step.set('phone');
  }

  private async run(operation: () => Promise<void>): Promise<boolean> {
    this._busy.set(true);
    this._error.set(null);
    try {
      await operation();
      return true;
    } catch (failure: unknown) {
      this._error.set(messageFrom(failure));
      return false;
    } finally {
      this._busy.set(false);
    }
  }
}

/**
 * Turns a failure into something a customer can act on.
 *
 * <p>The backend returns RFC 9457 problem+json with a stable `code` and a
 * deliberately vague `detail` for auth failures — it must not reveal whether an
 * account exists. That vagueness is preserved here rather than "improved".
 */
function messageFrom(failure: unknown): string {
  const problem = (failure as { error?: { code?: string; detail?: string }; status?: number });
  const code = problem?.error?.code;

  if (code === 'otp.too_many_requests') {
    return 'Too many codes requested. Please wait a few minutes and try again.';
  }
  if (code === 'otp.invalid') {
    return 'That code is not valid. Check it and try again, or request a new one.';
  }
  if (code === 'auth.failed') {
    return 'Email or password is incorrect.';
  }
  if (code === 'registration.phone_taken' || code === 'registration.email_taken') {
    return problem?.error?.detail ?? 'That account already exists. Try signing in instead.';
  }
  if (code === 'auth.account_disabled') {
    return 'This account is not active. Please contact support.';
  }
  if (problem?.status === 0) {
    return 'We could not reach the server. Check your connection and try again.';
  }
  return problem?.error?.detail ?? 'Something went wrong. Please try again.';
}
