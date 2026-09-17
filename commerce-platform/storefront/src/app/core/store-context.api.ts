import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, firstValueFrom, of, timeout } from 'rxjs';

/** Mirrors `StoreContextController.StoreContextView`. */
export interface StoreContextView {
  readonly storeCode: string;
  readonly name: string;
  readonly themeCode: string;
  readonly urlPath: string | null;
  readonly country: string;
  readonly defaultLocale: string;
  readonly defaultCurrency: string;
  readonly locales: readonly { code: string; name: string; nativeName: string }[];
  readonly currencies: readonly { code: string; name: string; symbol: string }[];
}

/** Mirrors `StoreContextController.SiteOption` — one storefront a shopper can switch to. */
export interface SiteOption {
  readonly storeCode: string;
  readonly name: string;
  readonly urlPath: string;
  readonly defaultCurrency: string;
  readonly isDefault: boolean;
}

/**
 * How long this read is allowed to take before the caller gives up on it.
 *
 * <p>Expressed with rxjs `timeout` rather than a racing promise, and that
 * distinction is the whole point: `timeout` unsubscribes, which cancels the
 * request. A promise race leaves the request in flight, and an in-flight request
 * keeps the application unstable — which under SSR means the renderer waits for
 * it anyway, and during the build's route extraction means `ng build` times out
 * instead of building.
 */
const STORE_CONTEXT_TIMEOUT_MS = 2000;

/**
 * The store's own identity, read once before the app renders.
 *
 * <p>Public and unauthenticated by design — a shopper needs to know which site
 * they are on strictly before they could hold any token.
 */
@Injectable({ providedIn: 'root' })
export class StoreContextApi {

  private readonly http = inject(HttpClient);

  /**
   * Resolves to `null` rather than rejecting when the store cannot be read. The
   * caller's fallback is a rendering decision, not an error to surface: this
   * read decides how the storefront looks, never whether it works.
   */
  current(prefix: string): Promise<StoreContextView | null> {
    const params = prefix ? { params: { path: prefix } } : {};
    return firstValueFrom(
      this.http.get<StoreContextView>('/storefront/v1/store-context', params).pipe(
        timeout(STORE_CONTEXT_TIMEOUT_MS),
        catchError(() => of(null))));
  }

  /** The switcher's options. An empty list simply hides the switcher. */
  sites(): Promise<readonly SiteOption[]> {
    return firstValueFrom(
      this.http.get<readonly SiteOption[]>('/storefront/v1/store-context/sites').pipe(
        timeout(STORE_CONTEXT_TIMEOUT_MS),
        catchError(() => of([]))));
  }
}
