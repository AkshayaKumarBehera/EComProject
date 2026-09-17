import { Injectable, signal, computed } from '@angular/core';
import { SiteOption, StoreContextView } from './store-context.api';

/**
 * The site the current URL belongs to.
 *
 * <p>Still called a market because that is what every link builder in this app
 * calls it, but it is now whatever the first path segment selects — which is a
 * store, and a store may be a vertical (`/electronics`) as readily as a
 * geography (`/in`). The backend owns that decision; see `store.url_path`.
 */
export interface Market {
  readonly code: string;        // 'IN-ELEC' — the store code
  readonly name: string;        // 'Kalā Electronics'
  readonly urlPrefix: string;   // 'electronics'  ->  /electronics/...
  readonly currency: string;    // 'INR'
  readonly locale: string;      // 'en-IN'
  readonly storeCode: string;   // the X-Store header value
}

/**
 * What renders before the server has answered, and what remains if it never
 * does. Deliberately not a real store: an empty prefix keeps generated links
 * at the site root, which is correct for a single-store deployment and
 * harmless for a multi-store one, where the first navigation re-resolves.
 */
const UNRESOLVED: Market = {
  code: '', name: '', urlPrefix: '', currency: 'INR', locale: 'en-IN', storeCode: '',
};

/**
 * The market and store for the current request, resolved once at bootstrap from
 * `/storefront/v1/store-context` and then read synchronously everywhere.
 *
 * <p>A signal rather than an observable because every consumer wants the current
 * value synchronously — templates, the HTTP interceptor and the currency pipe
 * all read it, and none of them care about the stream of past values.
 *
 * <p>The market lives in the URL path (`/electronics/...`), not in a cookie. A
 * cookie would serve different content from the same URL, which breaks both
 * search indexing and any shared cache in front of the app.
 */
@Injectable({ providedIn: 'root' })
export class StoreContextService {

  private readonly _market = signal<Market>(UNRESOLVED);
  private readonly _markets = signal<readonly Market[]>([]);

  readonly market = this._market.asReadonly();
  /** Every storefront a shopper can switch to; empty until resolved, which hides the switcher. */
  readonly markets = this._markets.asReadonly();
  readonly storeCode = computed(() => this._market().storeCode);
  readonly currency = computed(() => this._market().currency);
  readonly locale = computed(() => this._market().locale);
  readonly resolved = computed(() => this._market().storeCode !== '');

  /**
   * Adopts the store the backend resolved for this URL.
   *
   * <p>`urlPrefix` comes back from the server rather than being echoed from the
   * request, so a URL that fell back to the default store corrects itself: ask
   * for `/typo`, get the default store, and every link this page generates
   * points at that store's real prefix instead of propagating the typo.
   */
  adopt(context: StoreContextView): void {
    this._market.set({
      code: context.storeCode,
      name: context.name,
      urlPrefix: context.urlPath ?? '',
      currency: context.defaultCurrency,
      locale: context.defaultLocale,
      storeCode: context.storeCode,
    });
  }

  /** The storefronts the switcher offers. */
  adoptSites(sites: readonly SiteOption[]): void {
    this._markets.set(sites.map(site => ({
      code: site.storeCode,
      name: site.name,
      urlPrefix: site.urlPath,
      currency: site.defaultCurrency,
      locale: '',
      storeCode: site.storeCode,
    })));
  }

  /** The first path segment, which is what selects the store. */
  static prefixOf(path: string): string {
    return path.split('/').filter(Boolean)[0]?.toLowerCase() ?? '';
  }
}
