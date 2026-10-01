import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach } from 'vitest';
import { StoreContextService } from './store-context';
import { StoreContextView } from './store-context.api';
import { CommerceContextService } from './commerce-context';

const RESOLVED: StoreContextView = {
  storeCode: 'IN-WEB',
  name: 'Kalā',
  themeCode: 'kala',
  urlPath: 'apparel',
  country: 'IN',
  defaultLocale: 'en-IN',
  defaultCurrency: 'INR',
  locales: [],
  currencies: [],
};

/**
 * The URL prefix every generated link is built from.
 *
 * <p>These are about the state *before* the server answers. Every route in this
 * application begins with a `:market` segment, so an empty prefix does not
 * produce a harmless site-root link — it produces a broken one.
 */
describe('store context', () => {

  let context: StoreContextService;

  beforeEach(() => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()],
    });
    context = TestBed.inject(StoreContextService);
  });

  it('never builds a protocol-relative link, even with no prefix at all', () => {
    // The hand-written form this replaced produced `//cart`, which a browser
    // reads as http://cart/ — the shopper leaves the storefront. `/cart` is
    // still the wrong page (it matches `:market` and renders home), but a wrong
    // page on this site is recoverable and another host is not.
    expect(context.path('cart')).toBe('/cart');
    expect(context.path('c', 'kurtas')).toBe('/c/kurtas');
    expect(context.path()).toBe('/');
  });

  it('builds every storefront link from the resolved prefix', () => {
    context.assumeUrlPrefix(StoreContextService.prefixOf('/apparel/c/kurtas'));

    expect(context.path('cart')).toBe('/apparel/cart');
    expect(context.path('c', 'kurtas')).toBe('/apparel/c/kurtas');
    expect(context.path('orders', 'ORD-1001')).toBe('/apparel/orders/ORD-1001');
    expect(context.path()).toBe('/apparel');
  });

  it('gives the router one absolute path rather than a segment array', () => {
    context.assumeUrlPrefix('apparel');

    // ['', 'search'] is what the old call sites passed when the prefix was
    // empty, and the router resolves that against the root — reintroducing the
    // bug at the one call site that navigates instead of linking.
    expect(context.route('search')).toEqual(['/apparel/search']);
    expect(TestBed.inject(StoreContextService).route('search')[0].startsWith('//')).toBe(false);
  });

  it('points the site switcher at other stores, not at this one', () => {
    context.assumeUrlPrefix('apparel');

    expect(context.rootOf('electronics')).toBe('/electronics');
    // A store with no path segment of its own is the site root, not `//`.
    expect(context.rootOf('')).toBe('/');
  });

  it('does not claim the store resolved just because the URL had a segment', () => {
    context.assumeUrlPrefix('apparel');

    // The segment is not a store. Anything gated on a resolved store — the site
    // switcher, the theme — must keep waiting for the server.
    expect(context.resolved()).toBe(false);
    expect(context.storeCode()).toBe('');
  });

  it('lets the server correct a prefix the URL got wrong', () => {
    context.assumeUrlPrefix('typo');

    context.adopt(RESOLVED);

    // Asking for /typo resolves the default store, and every link this page
    // generates must point at that store's real prefix rather than repeating
    // the typo back.
    expect(context.market().urlPrefix).toBe('apparel');
    expect(context.resolved()).toBe(true);
  });

  it('ignores an empty segment rather than writing one', () => {
    context.assumeUrlPrefix(StoreContextService.prefixOf('/'));

    expect(context.market().urlPrefix).toBe('');
  });

  it('parses canonical country and storefront scope', () => {
    expect(StoreContextService.scopeOf('/in/apparel/c/kurtas')).toEqual({
      country: 'IN', storefront: 'apparel', tail: ['c', 'kurtas'],
    });
    expect(StoreContextService.prefixOf('/in/apparel/cart')).toBe('apparel');
    expect(StoreContextService.scopeOf('/in/c/kurtas')).toEqual({
      country: null, storefront: 'in', tail: ['c', 'kurtas'],
    });
  });

  it.each([
    ['in', 'IN'], ['us', 'US'], ['ae', 'AE'], ['uk', 'GB'], ['de', 'DE'], ['ca', 'CA'],
  ])('uses the same /country/storefront pattern for %s', (country, commerceCountry) => {
      expect(StoreContextService.scopeOf(`/${country}/apparel`)).toEqual({
        country: commerceCountry, storefront: 'apparel', tail: [],
      });
      expect(StoreContextService.scopeOf(`/${country}/apparel/c/kurtas`)).toEqual({
        country: commerceCountry, storefront: 'apparel', tail: ['c', 'kurtas'],
      });
  });

  it('renders ISO GB as the public UK country slug', () => {
    expect(StoreContextService.countryCode('uk')).toBe('GB');
    expect(StoreContextService.countrySlug('GB')).toBe('uk');
  });

  it('builds a canonical URL from the server-validated commerce scope', async () => {
    const commerce = TestBed.inject(CommerceContextService);
    const loading = commerce.load({ country: 'IN' });
    TestBed.inject(HttpTestingController).expectOne('/storefront/v1/context').flush({
      storeCode: 'IN-WEB', marketCode: 'INDIA', marketUrlPrefix: 'india', country: 'IN',
      currency: 'INR', language: 'en-IN', supportedCurrencies: ['INR'],
      supportedLanguages: ['en-IN'], supportedCountries: ['IN'],
      markets: [{ code: 'INDIA', name: 'India', urlPrefix: 'india', isDefault: true,
        country: 'IN', currency: 'INR', countries: ['IN'] }],
      headers: { market: 'X-Market', currency: 'X-Currency', language: 'X-Language',
        country: 'X-Country' },
    });
    await loading;
    context.adopt(RESOLVED);

    expect(context.path('c', 'kurtas')).toBe('/in/apparel/c/kurtas');
    expect(context.rootOf('electronics')).toBe('/in/electronics');
  });
});
