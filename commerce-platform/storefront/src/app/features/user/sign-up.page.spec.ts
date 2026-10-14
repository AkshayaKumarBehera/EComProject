import { TestBed } from '@angular/core/testing';
import { Component, provideZonelessChangeDetection } from '@angular/core';
import { provideRouter } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { SignUpPageComponent } from './sign-up.page';
import { UserApi } from './user.api';
import { StoreContextService } from '../../core/store-context';
import { CaptchaLoader, CaptchaApi } from '../../shared/captcha/captcha-loader';
import { CaptchaWidgetComponent } from '../../shared/captcha/captcha-widget';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';

@Component({ selector: 'app-site-header', template: '' }) class StubHeader {}
@Component({ selector: 'app-site-footer', template: '' }) class StubFooter {}

/**
 * The sign-up form's captcha: drawn only where the store asks for one, and
 * redrawn after every attempt, because the token that was sent is spent.
 */
describe('sign-up page captcha', () => {

  let api: Record<string, ReturnType<typeof vi.fn>>;
  let provider: CaptchaApi;
  let widgetOptions: Parameters<CaptchaApi['render']>[1];

  const open = async (captcha: { required: boolean; provider: string | null; siteKey: string | null }) => {
    localStorage.clear();
    api = {
      captcha: vi.fn(async () => captcha),
      requestRegistrationOtp: vi.fn(async () => undefined),
    };
    provider = {
      render: vi.fn((_h, o) => { widgetOptions = o; return 'w1'; }),
      reset: vi.fn(),
    };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(), provideRouter([]),
        { provide: UserApi, useValue: api },
        { provide: StoreContextService, useValue: { path: (p: string) => '/' + p, route: (p: string) => ['/', p] } },
        { provide: CaptchaLoader, useValue: { load: () => Promise.resolve(provider) } },
      ],
    });
    TestBed.overrideComponent(SignUpPageComponent, {
      remove: { imports: [SiteHeaderComponent, SiteFooterComponent] },
      add: { imports: [StubHeader, StubFooter] },
    });
    const fixture = TestBed.createComponent(SignUpPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    return fixture;
  };

  const submitPhone = async (fixture: Awaited<ReturnType<typeof open>>) => {
    const el = fixture.nativeElement as HTMLElement;
    (el.querySelector('#phone') as HTMLInputElement).value = '9800000001';
    el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('shows no challenge when the store asks for none', async () => {
    const fixture = await open({ required: false, provider: null, siteKey: null });

    expect((fixture.nativeElement as HTMLElement).querySelector('app-captcha-widget')).toBeNull();
    expect(provider.render).not.toHaveBeenCalled();
  });

  it('draws the provider\'s challenge, with the public key, when the store requires one', async () => {
    const fixture = await open({ required: true, provider: 'turnstile', siteKey: 'site-key-1' });

    expect((fixture.nativeElement as HTMLElement).querySelector('app-captcha-widget')).not.toBeNull();
    expect(widgetOptions.sitekey).toBe('site-key-1');
  });

  it('will not send the code until the challenge is solved, and says why', async () => {
    const fixture = await open({ required: true, provider: 'turnstile', siteKey: 'site-key-1' });

    await submitPhone(fixture);

    expect(api['requestRegistrationOtp']).not.toHaveBeenCalled();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('complete the captcha');
  });

  it('sends the solved token with the phone number', async () => {
    const fixture = await open({ required: true, provider: 'turnstile', siteKey: 'site-key-1' });
    widgetOptions.callback('solved-token');

    await submitPhone(fixture);

    expect(api['requestRegistrationOtp']).toHaveBeenCalledWith('9800000001', 'solved-token');
  });

  it('draws a fresh challenge after a refused attempt: the token that was sent is spent', async () => {
    const fixture = await open({ required: true, provider: 'turnstile', siteKey: 'site-key-1' });
    widgetOptions.callback('solved-token');
    api['requestRegistrationOtp'].mockRejectedValueOnce(
      { error: { code: 'captcha.failed', detail: 'The captcha could not be verified. Please try again.' } });

    await submitPhone(fixture);

    expect(provider.reset).toHaveBeenCalledWith('w1');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('could not be verified');
  });
});
