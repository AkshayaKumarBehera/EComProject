import { Injectable } from '@angular/core';

/** The slice of each provider's browser API the widget uses; all three share it. */
export interface CaptchaApi {
  render(host: HTMLElement, options: {
    sitekey: string;
    callback: (token: string) => void;
    'expired-callback': () => void;
    'error-callback': () => void;
  }): unknown;
  reset(widgetId: unknown): void;
  remove?(widgetId: unknown): void;
  /** reCAPTCHA only: its API is usable once this fires, not when the script loads. */
  ready?(callback: () => void): void;
}

interface ProviderScript { readonly src: string; readonly global: string }

/**
 * Each provider's script, in explicit-render mode: the widget is drawn where the
 * form puts it, not wherever the script finds a marked element.
 */
const PROVIDERS: Readonly<Record<string, ProviderScript>> = {
  recaptcha: { src: 'https://www.google.com/recaptcha/api.js?render=explicit', global: 'grecaptcha' },
  hcaptcha: { src: 'https://js.hcaptcha.com/1/api.js?render=explicit', global: 'hcaptcha' },
  turnstile: { src: 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit',
               global: 'turnstile' },
};

/**
 * Loads a captcha provider's script, once, and hands back its API.
 *
 * <p>Cached per provider so a second form (or a remount) does not add a second
 * script tag, and only the provider the server named is ever loaded — a store
 * without a captcha loads nothing from any of them.
 */
@Injectable({ providedIn: 'root' })
export class CaptchaLoader {

  private readonly loaded = new Map<string, Promise<CaptchaApi>>();

  load(provider: string): Promise<CaptchaApi> {
    const script = PROVIDERS[provider];
    if (!script) return Promise.reject(new Error(`Unknown captcha provider: ${provider}`));

    let pending = this.loaded.get(provider);
    if (!pending) {
      pending = this.inject(script);
      this.loaded.set(provider, pending);
      // A failed load must be retryable, not remembered as failed forever.
      pending.catch(() => this.loaded.delete(provider));
    }
    return pending;
  }

  private inject(script: ProviderScript): Promise<CaptchaApi> {
    return new Promise<CaptchaApi>((resolve, reject) => {
      const api = () => (globalThis as unknown as Record<string, CaptchaApi | undefined>)[script.global];
      const ready = () => {
        const found = api();
        if (!found) return reject(new Error('Captcha script loaded without its API'));
        if (found.ready) found.ready(() => resolve(found)); else resolve(found);
      };

      if (api()) return ready();

      const tag = document.createElement('script');
      tag.src = script.src;
      tag.async = true;
      tag.defer = true;
      tag.onload = ready;
      tag.onerror = () => reject(new Error('Captcha script could not be loaded'));
      document.head.appendChild(tag);
    });
  }
}
