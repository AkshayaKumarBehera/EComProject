import { Injectable, signal, computed } from '@angular/core';

/** A market is the customer-facing country context; a store is the brand within it. */
export interface Market {
  readonly code: string;        // 'IN'
  readonly name: string;        // 'India'
  readonly urlPrefix: string;   // 'in'  ->  /in/...
  readonly currency: string;    // 'INR'
  readonly locale: string;      // 'en-IN'
  readonly storeCode: string;   // 'IN-WEB' — the X-Store header value
}

/**
 * Markets this storefront serves.
 *
 * <p>Hard-coded for now and read from the backend later; the shape matches the
 * `market` table so swapping the source is a one-line change.
 */
export const MARKETS: readonly Market[] = [
  { code: 'IN', name: 'India',  urlPrefix: 'in', currency: 'INR', locale: 'en-IN', storeCode: 'IN-WEB' },
  { code: 'AE', name: 'UAE',    urlPrefix: 'ae', currency: 'AED', locale: 'en-AE', storeCode: 'AE-WEB' },
];

/**
 * The market and store for the current request, resolved once at bootstrap.
 *
 * <p>A signal rather than an observable because every consumer wants the current
 * value synchronously — templates, the HTTP interceptor and the currency pipe all
 * read it, and none of them care about the stream of past values.
 *
 * <p>The market lives in the URL path (`/in/...`), not in a cookie. A cookie
 * would serve different content from the same URL, which breaks both search
 * indexing and any shared cache in front of the app.
 */
@Injectable({ providedIn: 'root' })
export class StoreContextService {

  private readonly _market = signal<Market>(MARKETS[0]);

  readonly market = this._market.asReadonly();
  readonly storeCode = computed(() => this._market().storeCode);
  readonly currency = computed(() => this._market().currency);
  readonly locale = computed(() => this._market().locale);
  readonly markets = MARKETS;

  /** Resolves from the first path segment; falls back to the default market. */
  resolveFromPath(path: string): Market {
    const prefix = path.split('/').filter(Boolean)[0]?.toLowerCase();
    const match = MARKETS.find(m => m.urlPrefix === prefix);
    if (match) this._market.set(match);
    return this._market();
  }

  select(code: string): void {
    const match = MARKETS.find(m => m.code === code);
    if (match) this._market.set(match);
  }
}
