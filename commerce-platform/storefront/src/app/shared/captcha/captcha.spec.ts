import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { CaptchaLoader, CaptchaApi } from './captcha-loader';
import { CaptchaWidgetComponent } from './captcha-widget';

/**
 * The captcha widget and the loader behind it.
 *
 * <p>No provider script is ever fetched here: the loader is faked for the widget,
 * and the loader itself is exercised against a provider global planted on the
 * window, which is exactly what a real script's load leaves behind.
 */
describe('captcha loader', () => {

  const g = globalThis as unknown as Record<string, unknown>;
  afterEach(() => { delete g['turnstile']; delete g['grecaptcha']; delete g['hcaptcha']; });

  const api = (extra: Partial<CaptchaApi> = {}): CaptchaApi =>
    ({ render: vi.fn(), reset: vi.fn(), ...extra });

  it('hands back an already-present provider API without adding a script tag', async () => {
    const turnstile = api();
    g['turnstile'] = turnstile;
    const tags = document.head.querySelectorAll('script').length;

    expect(await TestBed.inject(CaptchaLoader).load('turnstile')).toBe(turnstile);
    expect(document.head.querySelectorAll('script').length).toBe(tags);
  });

  it('waits for reCAPTCHA\'s ready(), because its API is not usable at script load', async () => {
    let fire: () => void = () => undefined;
    const recaptcha = api({ ready: cb => { fire = cb; } });
    g['grecaptcha'] = recaptcha;

    let resolved = false;
    const loading = TestBed.inject(CaptchaLoader).load('recaptcha').then(a => { resolved = true; return a; });
    await Promise.resolve();
    expect(resolved).toBe(false);

    fire();
    expect(await loading).toBe(recaptcha);
  });

  it('refuses a provider it does not know, rather than loading an arbitrary script', async () => {
    await expect(TestBed.inject(CaptchaLoader).load('friendlycaptcha')).rejects.toThrow('Unknown captcha provider');
  });
});

describe('captcha widget', () => {

  let provider: CaptchaApi;
  let options: Parameters<CaptchaApi['render']>[1];

  const build = async (loadFails = false) => {
    provider = {
      render: vi.fn((_host, opts) => { options = opts; return 'widget-1'; }),
      reset: vi.fn(),
      remove: vi.fn(),
    };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), {
        provide: CaptchaLoader,
        useValue: { load: vi.fn(() => loadFails ? Promise.reject(new Error('blocked')) : Promise.resolve(provider)) },
      }],
    });
    const fixture = TestBed.createComponent(CaptchaWidgetComponent);
    fixture.componentRef.setInput('provider', 'turnstile');
    fixture.componentRef.setInput('siteKey', 'site-key-1');
    const solved: string[] = [];
    let cleared = 0;
    fixture.componentInstance.solved.subscribe(t => solved.push(t));
    fixture.componentInstance.cleared.subscribe(() => cleared++);
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    return { fixture, solved, cleared: () => cleared };
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('draws the provider\'s challenge with the public site key', async () => {
    await build();

    expect(provider.render).toHaveBeenCalledTimes(1);
    expect(options.sitekey).toBe('site-key-1');
  });

  it('reports the token when the shopper solves it', async () => {
    const { solved } = await build();

    options.callback('token-abc');

    expect(solved).toEqual(['token-abc']);
  });

  it('reports that the token is gone when it expires or the provider errors', async () => {
    const { cleared } = await build();

    options['expired-callback']();
    options['error-callback']();

    expect(cleared()).toBe(2);
  });

  it('draws a fresh challenge on reset, and says the old token is no longer good', async () => {
    const { fixture, cleared } = await build();

    fixture.componentInstance.reset();

    expect(provider.reset).toHaveBeenCalledWith('widget-1');
    expect(cleared()).toBe(1);
  });

  it('removes the challenge when it goes away', async () => {
    const { fixture } = await build();

    fixture.destroy();

    expect(provider.remove).toHaveBeenCalledWith('widget-1');
  });

  it('says so, instead of leaving a blank space, when the provider cannot be loaded', async () => {
    const { fixture } = await build(true);

    expect((fixture.nativeElement as HTMLElement).textContent)
      .toContain('could not load the verification step');
  });
});
