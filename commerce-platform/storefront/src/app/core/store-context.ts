import { Injectable, computed, inject, signal } from '@angular/core';
import { SiteOption, StoreContextView } from './store-context.api';
import { CommerceContextService } from './commerce-context';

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

export interface StorefrontUrlScope {
  readonly country: string | null;
  readonly storefront: string;
  readonly tail: readonly string[];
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

  private readonly commerce = inject(CommerceContextService);

  private readonly _market = signal<Market>(UNRESOLVED);
  private readonly _markets = signal<readonly Market[]>([]);

  readonly market = this._market.asReadonly();
  /** Every storefront a shopper can switch to; empty until resolved, which hides the switcher. */
  readonly markets = this._markets.asReadonly();
  readonly storeCode = computed(() => this._market().storeCode);

  /**
   * The currency and language prices are shown in.
   *
   * <p>Deferred to the commerce context whenever a market has resolved, because
   * that is where they are actually decided — a market may offer a currency its
   * store's record never mentions. The store's own values remain the answer on a
   * deployment with no markets configured, which is what keeps the twelve
   * formatting call sites reading this service unchanged rather than each having
   * to know which of the two contexts applies today.
   */
  readonly currency = computed(() =>
    this.commerce.currency() || this._market().currency);
  readonly locale = computed(() =>
    this.commerce.language() || this._market().locale);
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

  /**
   * Takes the market segment from the URL the app was loaded with, before the
   * server has answered.
   *
   * <p>Without this, a store-context read that fails or times out leaves
   * `urlPrefix` empty — and every route in this application begins with a
   * `:market` segment. Every link the header builds is then `/${''}/cart`,
   * which is `//cart`: a *protocol-relative* URL that a browser resolves to
   * `http://cart/`. A failed read would take the shopper off the site
   * altogether, which is a worse outcome than the unstyled page the timeout was
   * designed to avoid.
   *
   * <p>The URL already carries the market, so it is the honest fallback. It is
   * an assumption, not a resolution: `resolved()` stays false, because no store
   * has been identified — only the segment it would live under. The server's
   * answer overwrites it, so a URL that fell back to the default store still
   * corrects itself rather than propagating a typo.
   */
  assumeUrlPrefix(prefix: string): void {
    if (!prefix) return;
    this._market.update(market => ({ ...market, urlPrefix: prefix }));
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

  /**
   * A URL inside the current store — the one place a storefront link is built.
   *
   * <pre>
   * path('cart')          ->  /in/apparel/cart
   * path('c', 'kurtas')   ->  /in/apparel/c/kurtas
   * path()                ->  /in/apparel
   * </pre>
   *
   * <p>Centralised because the hand-written form, {@code `/${urlPrefix}/cart`},
   * has a failure mode that is invisible at the call site: with no prefix it
   * produces {@code //cart}, which is a <em>protocol-relative</em> URL. A
   * browser reads that as {@code http://cart/} and the shopper leaves the
   * storefront. Thirty call sites each carrying that hazard is thirty chances
   * to ship it; one is a place to fix it.
   *
   * <p>With no prefix this returns {@code /cart} rather than {@code //cart}.
   * That is still not right — every page route begins with a `:market` segment,
   * so {@code /cart} matches `:market` and renders the home page — but landing
   * on the wrong page of this site is recoverable, and being sent to another
   * host is not. {@link #assumeUrlPrefix} is what stops it arising in the first
   * place; this is the floor under it.
   *
   * <p>Segments are joined, not encoded, which is what the call sites it
   * replaces did. Product and category codes are already URL-safe; changing
   * that here would quietly re-shape live URLs.
   */
  path(...segments: readonly string[]): string {
    const country = StoreContextService.countrySlug(this.commerce.country());
    const prefix = this._market().urlPrefix;
    const parts = [country, prefix, ...segments]
      .filter(segment => segment !== '' && segment != null);
    return '/' + parts.join('/');
  }

  /**
   * The same URL as router commands, for {@code navigate} and
   * {@code createUrlTree}.
   *
   * <p>A single absolute path rather than a segment array, so the empty-prefix
   * case cannot reappear as {@code ['', 'search']} — which the router resolves
   * against the root and turns back into the bug this replaced.
   */
  route(...segments: readonly string[]): string[] {
    return [this.path(...segments)];
  }

  /** Parses both canonical /country/storefront URLs and legacy /storefront URLs. */
  static scopeOf(path: string): StorefrontUrlScope {
    const parts = path.split('/').filter(Boolean);
    const legacyChildren = new Set([
      'c', 'p', 'stores', 'wishlist', 'sign-in', 'sign-up', 'search', 'cart',
      'checkout', 'account', 'orders',
    ]);
    const scoped = parts.length >= 2 && /^[a-z]{2}$/i.test(parts[0])
      && !legacyChildren.has(parts[1].toLowerCase());
    return scoped
      ? { country: this.countryCode(parts[0]), storefront: parts[1].toLowerCase(),
          tail: parts.slice(2) }
      : { country: null, storefront: parts[0]?.toLowerCase() ?? '',
          tail: parts.slice(1) };
  }

  /** Public URLs use the familiar UK slug; commerce data uses ISO 3166 GB. */
  static countryCode(slug: string): string {
    const code = slug.toUpperCase();
    return code === 'UK' ? 'GB' : code;
  }

  /** Inverse of {@link countryCode}, used when generating canonical URLs. */
  static countrySlug(code: string | null | undefined): string {
    if (!code) return '';
    return code.toUpperCase() === 'GB' ? 'uk' : code.toLowerCase();
  }

  static prefixOf(path: string): string {
    return this.scopeOf(path).storefront;
  }

  static tailOf(path: string): readonly string[] {
    return this.scopeOf(path).tail;
  }

  /**
   * The root of <em>another</em> store, for the site switcher.
   *
   * <p>Deliberately separate from {@link #path}: that one builds links inside
   * the store being browsed, and a switcher's whole purpose is to point
   * somewhere else.
   */
  rootOf(urlPrefix: string): string {
    const country = StoreContextService.countrySlug(this.commerce.country());
    const parts = [country, urlPrefix].filter(Boolean);
    return parts.length ? `/${parts.join('/')}` : '/';
  }
}
