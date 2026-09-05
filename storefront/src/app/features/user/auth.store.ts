import { Injectable, signal, computed, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../../core/safe-storage';

interface Tokens {
  readonly customerId: string;
  readonly accessToken: string;
  readonly refreshToken: string;
  readonly expiresAt: number;
}

/**
 * The signed-in customer's tokens.
 *
 * <p>Held in `localStorage` rather than a cookie, because the backend is
 * deliberately stateless and cookie-free — adding one would reintroduce CSRF for
 * a session the server does not keep. The trade is that a script on this origin
 * could read the token, which is what makes the fifteen-minute access-token
 * lifetime and refresh rotation load-bearing rather than decorative.
 *
 * <p>Storage is guarded by a platform check: `localStorage` does not exist during
 * server rendering, and touching it there breaks SSR outright.
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {

  private static readonly KEY = 'kala.auth';

  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
  private readonly _tokens = signal<Tokens | null>(null);

  readonly customerId = computed(() => this._tokens()?.customerId ?? null);
  readonly isSignedIn = computed(() => this._tokens() !== null);

  constructor() {
    if (this.isBrowser) this.restore();
  }

  /** Null when signed out — the interceptor omits the header rather than sending "Bearer null". */
  accessToken(): string | null {
    return this._tokens()?.accessToken ?? null;
  }

  signIn(tokens: { customerId: string; accessToken: string; refreshToken: string;
                   expiresInSeconds: number }): void {
    const stored: Tokens = {
      customerId: tokens.customerId,
      accessToken: tokens.accessToken,
      refreshToken: tokens.refreshToken,
      expiresAt: Date.now() + tokens.expiresInSeconds * 1000,
    };
    this._tokens.set(stored);
    this.persist(stored);
  }

  signOut(): void {
    this._tokens.set(null);
    if (this.isBrowser) safeStorage.remove(AuthStore.KEY);
  }

  private persist(tokens: Tokens): void {
    if (this.isBrowser) safeStorage.write(AuthStore.KEY, JSON.stringify(tokens));
  }

  private restore(): void {
    const raw = safeStorage.read(AuthStore.KEY);
    if (!raw) return;
    try {
      const tokens = JSON.parse(raw) as Tokens;
      // An expired access token is discarded rather than sent. Refresh rotation
      // will replace it; presenting a stale one just earns a 401 per request.
      if (tokens.expiresAt > Date.now()) this._tokens.set(tokens);
      else safeStorage.remove(AuthStore.KEY);
    } catch {
      safeStorage.remove(AuthStore.KEY);   // a corrupt entry is not worth recovering
    }
  }
}
