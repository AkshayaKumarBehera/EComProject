import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { Router, provideRouter } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { StaffLoginPageComponent } from './login.page';
import { SsoCompletePageComponent } from './sso-complete.page';
import { StaffAuthStore } from './staff-auth.store';
import { StaffAuthApi } from './staff-auth.api';

/**
 * Single sign-on in the back office.
 *
 * <p>Two promises: it is an addition — the email and password form is on the page
 * whatever the provider is doing — and no token ever travels in a URL, only a
 * one-time ticket that is removed from the address bar the moment it is read.
 */
describe('login page: single sign-on', () => {

  const open = async (providers: () => Promise<unknown>) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(), provideRouter([]),
        { provide: StaffAuthApi, useValue: { ssoProviders: vi.fn(providers) } },
        { provide: StaffAuthStore, useValue: { signIn: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(StaffLoginPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  it('offers a button per provider the server has switched on', async () => {
    const el = await open(async () => [{ code: 'okta', name: 'Okta' }]);

    const link = el.querySelector('a.secondary') as HTMLAnchorElement;
    expect(link.textContent).toContain('Sign in with Okta');
    // A real navigation to the server, which redirects out to the provider.
    expect(link.getAttribute('href')).toBe('/staff/auth/sso/okta/start');
  });

  it('keeps the password form beside it: the fallback is always there', async () => {
    const el = await open(async () => [{ code: 'okta', name: 'Okta' }]);

    expect(el.querySelector('input[name="email"]')).not.toBeNull();
    expect(el.querySelector('input[name="password"]')).not.toBeNull();
    expect(el.querySelector('button[type="submit"]')).not.toBeNull();
  });

  it('shows no button, and the page as it always was, when no provider is switched on', async () => {
    const el = await open(async () => []);

    expect(el.querySelector('a.secondary')).toBeNull();
    expect(el.querySelector('.or')).toBeNull();
    expect(el.querySelector('input[name="password"]')).not.toBeNull();
  });

  it('is unaffected when the list of providers cannot be read', async () => {
    const el = await open(async () => { throw { status: 500 }; });

    expect(el.querySelector('a.secondary')).toBeNull();
    expect(el.querySelector('input[name="password"]')).not.toBeNull();
    expect(el.querySelector('.error')).toBeNull();
  });
});

describe('single sign-on landing page', () => {

  let signInWithTicket: ReturnType<typeof vi.fn>;
  let navigate: ReturnType<typeof vi.fn>;

  const land = async (hash: string) => {
    history.replaceState(null, '', '/sso/complete' + hash);
    navigate = vi.fn();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(), provideRouter([]),
        { provide: StaffAuthStore, useValue: { signInWithTicket } },
      ],
    });
    TestBed.inject(Router).navigateByUrl = navigate as never;
    const fixture = TestBed.createComponent(SsoCompletePageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  beforeEach(() => { signInWithTicket = vi.fn().mockResolvedValue(undefined); });

  it('trades the ticket for a session and goes in', async () => {
    await land('#ticket=one-time-ticket');

    expect(signInWithTicket).toHaveBeenCalledWith('one-time-ticket');
    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('removes the ticket from the address bar as soon as it is read', async () => {
    await land('#ticket=one-time-ticket');

    expect(location.hash).toBe('');
    expect(location.href).not.toContain('one-time-ticket');
  });

  it.each([
    ['provider_denied', 'did not go through'],
    ['session_expired', 'took too long'],
    ['email_not_verified', 'not verified your email'],
    ['not_provisioned', 'no back-office account'],
    ['identity_mismatch', 'already linked'],
    ['provider_unavailable', 'not available right now'],
  ])('says what to do after %s, and offers the password form', async (reason, words) => {
    const el = await land('#error=' + reason);

    expect(el.querySelector('.error')?.textContent).toContain(words);
    expect(el.querySelector('a.btn')?.textContent).toContain('email and password');
    expect(signInWithTicket).not.toHaveBeenCalled();
    expect(navigate).not.toHaveBeenCalled();
  });

  it('gives a generic answer, not a raw code, for a reason it does not know', async () => {
    const el = await land('#error=something_new');

    expect(el.querySelector('.error')?.textContent).toContain('Single sign-on failed');
    expect(el.querySelector('.error')?.textContent).not.toContain('something_new');
  });

  it('explains a visit with nothing in the URL', async () => {
    const el = await land('');

    expect(el.querySelector('.error')?.textContent).toContain('no sign-in in progress');
    expect(signInWithTicket).not.toHaveBeenCalled();
  });

  it('sends a ticket that was spent or expired back to the form, not into the app', async () => {
    signInWithTicket.mockRejectedValue({ status: 401 });
    const el = await land('#ticket=stale');

    expect(el.querySelector('.error')?.textContent).toContain('took too long');
    expect(navigate).not.toHaveBeenCalled();
  });
});

describe('staff auth store: ticket sign-in', () => {

  const tokens = { customerId: 'staff-1', accessToken: 'access', expiresInSeconds: 900, refreshToken: 'refresh' };
  const profile = { id: 'staff-1', email: 'ada@example.com', displayName: 'Ada', status: 'ACTIVE', roles: ['MERCHANDISER'] };

  it('creates the same session a password sign-in does', async () => {
    localStorage.clear();
    const api = {
      ssoExchange: vi.fn().mockResolvedValue(tokens), login: vi.fn().mockResolvedValue(tokens),
      me: vi.fn().mockResolvedValue(profile),
    };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), { provide: StaffAuthApi, useValue: api }],
    });
    const store = TestBed.inject(StaffAuthStore);

    await store.signInWithTicket('ticket');

    expect(api.ssoExchange).toHaveBeenCalledWith('ticket');
    expect(api.me).toHaveBeenCalledWith('access');
    expect(store.isSignedIn()).toBe(true);
    expect(store.accessToken()).toBe('access');
    expect(store.has('MERCHANDISER')).toBe(true);
    expect(localStorage.getItem('kala.staff.auth')).toContain('refresh');
  });

  it('leaves the store signed out if the ticket is refused', async () => {
    localStorage.clear();
    const api = { ssoExchange: vi.fn().mockRejectedValue({ status: 401 }), me: vi.fn() };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), { provide: StaffAuthApi, useValue: api }],
    });
    const store = TestBed.inject(StaffAuthStore);

    await expect(store.signInWithTicket('stale')).rejects.toBeTruthy();

    expect(store.isSignedIn()).toBe(false);
    expect(api.me).not.toHaveBeenCalled();
  });
});
