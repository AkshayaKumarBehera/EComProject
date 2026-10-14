import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { UserStore } from './user.store';
import { UserApi } from './user.api';

/**
 * The sign-in and sign-up flows.
 *
 * <p>The tests that matter here are about what the UI must *not* reveal. The
 * backend deliberately answers identically for known and unknown identifiers,
 * and a client that branches on the response undoes that protection without
 * changing a single line of server code.
 */
describe('user store', () => {

  const tokens = { customerId: 'c1', accessToken: 'a', expiresInSeconds: 900, refreshToken: 'r' };

  let api: Record<string, ReturnType<typeof vi.fn>>;

  const build = (): UserStore => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), { provide: UserApi, useValue: api }],
    });
    return TestBed.inject(UserStore);
  };

  beforeEach(() => {
    localStorage.clear();
    api = {
      requestLoginOtp: vi.fn(async () => undefined),
      loginWithOtp: vi.fn(async () => tokens),
      loginWithPassword: vi.fn(async () => tokens),
      requestRegistrationOtp: vi.fn(async () => undefined),
      register: vi.fn(async () => tokens),
      captcha: vi.fn(async () => ({ required: false, provider: null, siteKey: null })),
      profile: vi.fn(async () => ({ id: 'c1', email: 'a@b.c', phone: '9800000001',
        firstName: 'Ananya', lastName: 'Sen', phoneVerified: true, emailVerified: false,
        hasPassword: false, preferredLocale: null })),
    };
  });

  it('advances to the code step whether or not the number is registered', async () => {
    const store = build();
    await store.sendOtp('9800000001');

    // The endpoint is silent about existence by design; branching here would
    // turn the sign-in screen into a way to test which numbers shop with us.
    expect(store.step()).toBe('otp');
    expect(store.error()).toBeNull();
  });

  it('signs in and loads the profile on a correct code', async () => {
    const store = build();
    await store.sendOtp('9800000001');
    const ok = await store.verifyOtp('123456');

    expect(ok).toBe(true);
    expect(store.isSignedIn()).toBe(true);
    expect(store.displayName()).toBe('Ananya');
  });

  it('keeps the failure vague when a password is wrong', async () => {
    const store = build();
    api['loginWithPassword'].mockRejectedValueOnce({ error: { code: 'auth.failed' } });

    await store.signInWithPassword('a@b.c', 'wrong');

    // Identical to the message for an unknown email, which is the point.
    expect(store.error()).toBe('Email or password is incorrect.');
    expect(store.isSignedIn()).toBe(false);
  });

  it('explains rate limiting in terms a customer can act on', async () => {
    const store = build();
    api['requestLoginOtp'].mockRejectedValueOnce({ error: { code: 'otp.too_many_requests' } });

    await store.sendOtp('9800000001');

    expect(store.error()).toContain('wait a few minutes');
    expect(store.step()).toBe('phone');
  });

  it('holds the sign-up code rather than spending it early', async () => {
    const store = build();
    await store.sendRegistrationOtp('9800000001');
    store.captureOtp('123456');

    // An OTP is single-use: verifying it separately would burn it before the
    // details are submitted, and the customer would have to start again.
    expect(store.signUpStep()).toBe('details');
    expect(api['loginWithOtp']).not.toHaveBeenCalled();

    await store.completeSignUp({ email: 'a@b.c', firstName: 'Ananya', lastName: 'Sen' });
    expect(api['register']).toHaveBeenCalledWith(
      expect.objectContaining({ phone: '9800000001', otp: '123456' }));
  });

  it('points an existing account at sign-in instead of failing silently', async () => {
    const store = build();
    await store.sendRegistrationOtp('9800000001');
    store.captureOtp('123456');
    api['register'].mockRejectedValueOnce({
      error: { code: 'registration.phone_taken', detail: 'This number is already registered.' } });

    const created = await store.completeSignUp(
      { email: 'a@b.c', firstName: 'Ananya', lastName: 'Sen' });

    expect(created).toBe(false);
    expect(store.error()).toContain('already registered');
  });

  it('clears the session on sign out', async () => {
    const store = build();
    await store.sendOtp('9800000001');
    await store.verifyOtp('123456');

    store.signOut();

    expect(store.isSignedIn()).toBe(false);
    expect(store.profile()).toBeNull();
  });

  // ------------------------------------------------------------------ captcha

  describe('captcha at sign-up', () => {

    const required = { required: true, provider: 'turnstile', siteKey: 'site-key-1' };

    it('has no challenge when the store asks for none', async () => {
      const store = build();
      await store.loadCaptcha();

      expect(store.captcha()).toBeNull();
    });

    it('takes the challenge the server describes', async () => {
      api['captcha'].mockResolvedValue(required);
      const store = build();
      await store.loadCaptcha();

      expect(store.captcha()).toEqual(required);
    });

    it('says so when the question cannot be answered, rather than showing a form that can only fail', async () => {
      api['captcha'].mockRejectedValue({ status: 500 });
      const store = build();
      await store.loadCaptcha();

      expect(store.captcha()).toBeNull();
      expect(store.error()).toContain('could not load the sign-up check');
    });

    it('sends the code request exactly as before when there is no captcha', async () => {
      const store = build();
      await store.loadCaptcha();
      await store.sendRegistrationOtp('9800000001');

      expect(api['requestRegistrationOtp']).toHaveBeenCalledWith('9800000001', null);
      expect(store.signUpStep()).toBe('otp');
    });

    it('does not ask for a code until the challenge is solved', async () => {
      api['captcha'].mockResolvedValue(required);
      const store = build();
      await store.loadCaptcha();

      expect(await store.sendRegistrationOtp('9800000001')).toBe(false);

      expect(api['requestRegistrationOtp']).not.toHaveBeenCalled();   // no SMS for an unsolved form
      expect(store.error()).toContain('complete the captcha');
      expect(store.signUpStep()).toBe('phone');
    });

    it('sends the solved token with the request', async () => {
      api['captcha'].mockResolvedValue(required);
      const store = build();
      await store.loadCaptcha();
      store.setCaptchaToken('solved-token');

      expect(await store.sendRegistrationOtp('9800000001')).toBe(true);

      expect(api['requestRegistrationOtp']).toHaveBeenCalledWith('9800000001', 'solved-token');
      expect(store.signUpStep()).toBe('otp');
    });

    it('treats the token as spent after a failed attempt, so it cannot be sent twice', async () => {
      api['captcha'].mockResolvedValue(required);
      api['requestRegistrationOtp'].mockRejectedValueOnce(
        { error: { code: 'captcha.failed', detail: 'The captcha could not be verified. Please try again.' } });
      const store = build();
      await store.loadCaptcha();
      store.setCaptchaToken('solved-token');

      expect(await store.sendRegistrationOtp('9800000001')).toBe(false);
      expect(store.error()).toContain('could not be verified');

      // Without a fresh solve, the second try never leaves the browser.
      api['requestRegistrationOtp'].mockClear();
      expect(await store.sendRegistrationOtp('9800000001')).toBe(false);
      expect(api['requestRegistrationOtp']).not.toHaveBeenCalled();
    });

    it('clears the prompt once a challenge is solved', async () => {
      api['captcha'].mockResolvedValue(required);
      const store = build();
      await store.loadCaptcha();
      await store.sendRegistrationOtp('9800000001');
      expect(store.error()).not.toBeNull();

      store.setCaptchaToken('solved-token');

      expect(store.error()).toBeNull();
    });

    it('a token that expires is no longer sent', async () => {
      api['captcha'].mockResolvedValue(required);
      const store = build();
      await store.loadCaptcha();
      store.setCaptchaToken('solved-token');
      store.setCaptchaToken(null);   // the widget reports expiry

      expect(await store.sendRegistrationOtp('9800000001')).toBe(false);
      expect(api['requestRegistrationOtp']).not.toHaveBeenCalled();
    });
  });
});
