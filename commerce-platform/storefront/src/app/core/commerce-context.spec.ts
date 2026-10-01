import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach, afterEach } from 'vitest';
import { CommerceContextService } from './commerce-context';
import { CommerceContextView } from './commerce-context.api';
import { safeStorage } from './safe-storage';

const CONTEXT: CommerceContextView = {
  storeCode: 'KALA-IN',
  marketCode: 'IN',
  marketUrlPrefix: 'india',
  country: 'IN',
  currency: 'INR',
  language: 'en-IN',
  supportedCurrencies: ['INR'],
  supportedLanguages: ['en-IN'],
  supportedCountries: ['IN'],
  markets: [{ code: 'IN', name: 'India', urlPrefix: 'india', isDefault: true, country: 'IN', currency: 'INR',
              countries: ['IN'] }],
  headers: { market: 'X-Market', currency: 'X-Currency', language: 'X-Language',
             country: 'X-Country' },
};

/**
 * The shopper's selection, and the one rule that governs all of it: the server
 * decides. Everything here is about what the client must *not* take on trust —
 * its own stored choice included.
 */
describe('commerce context', () => {

  let service: CommerceContextService;
  let http: HttpTestingController;

  beforeEach(() => {
    safeStorage.remove('kala.commerce-selection');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CommerceContextService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => safeStorage.remove('kala.commerce-selection'));

  it('sends a saved selection on the very first context request', async () => {
    // The header names used to come from the context response, so the request
    // that fetched the context could not carry a saved choice. A shopper who had
    // chosen the US market was served the default market's prices on every first
    // page load and only switched after the app had rendered.
    safeStorage.write('kala.commerce-selection',
      JSON.stringify({ marketCode: 'US', currency: 'USD', language: null }));

    const loading = service.load();
    const request = http.expectOne('/storefront/v1/context');

    expect(service.selectionHeaders()).toEqual({ 'X-Market': 'US', 'X-Currency': 'USD' });

    request.flush({ ...CONTEXT, marketCode: 'US', currency: 'USD' });
    await loading;
  });

  it('uses country from a canonical URL on the first request', async () => {
    const loading = service.load({ country: 'IN' });
    const request = http.expectOne('/storefront/v1/context');

    expect(service.selectionHeaders()).toEqual({ 'X-Country': 'IN' });

    request.flush(CONTEXT);
    await loading;
    expect(service.selectionHeaders()).toEqual({ 'X-Country': 'IN' });
  });

  it('stops re-sending a saved choice the server did not honour', async () => {
    safeStorage.write('kala.commerce-selection',
      JSON.stringify({ marketCode: 'US', currency: null, language: null }));

    const loading = service.load();
    // The US market was archived; the server quietly resolves the default. A
    // stored value that keeps losing would otherwise be re-sent forever.
    http.expectOne('/storefront/v1/context').flush(CONTEXT);
    await loading;

    expect(service.selectionHeaders()['X-Market']).toBeUndefined();
  });

  it('keeps only the field the shopper actually chose', async () => {
    const loading = service.load();
    http.expectOne('/storefront/v1/context').flush(CONTEXT);
    await loading;

    const applying = service.select({ marketCode: 'IN' });
    http.expectOne(r => r.method === 'PUT').flush({ context: CONTEXT, cart: null });
    await applying;

    // Storing the whole resolved context would pin a currency and language the
    // shopper never picked, and the market's own defaults could never take over.
    expect(service.selectionHeaders()).toEqual({ 'X-Market': 'IN' });
  });

  it('sends no selection headers until the shopper has chosen something', async () => {
    const loading = service.load();
    http.expectOne('/storefront/v1/context').flush(CONTEXT);
    await loading;

    expect(service.selectionHeaders())
      .toEqual({});
  });

  it('stores a selection only after the server accepted it', async () => {
    const loading = service.load();
    http.expectOne('/storefront/v1/context').flush(CONTEXT);
    await loading;

    const rejected = service.select({ marketCode: 'UK' }).catch(() => 'refused');
    http.expectOne(r => r.method === 'PUT').flush(
      { code: 'context.market_unavailable', detail: "'UK' is not a market of this site" },
      { status: 422, statusText: 'Unprocessable Entity' });

    expect(await rejected).toBe('refused');
    // A refused choice that got stored would be re-sent on every future request,
    // pinning the shopper to a market the site does not serve.
    expect(safeStorage.read('kala.commerce-selection')).toBeNull();
    expect(service.error()).toContain('not a market of this site');
  });

  it('adopts what the server resolved, not what was asked for', async () => {
    const loading = service.load();
    http.expectOne('/storefront/v1/context').flush(CONTEXT);
    await loading;

    const applying = service.select({ marketCode: 'IN', currency: 'INR' });
    http.expectOne(r => r.method === 'PUT').flush({
      // The server answers with USD — the market's own default after the asked-for
      // currency was dropped. The client must render that, not its own request.
      context: { ...CONTEXT, currency: 'USD' },
      cart: null,
    });
    await applying;

    expect(service.currency()).toBe('USD');
    expect(service.selectionHeaders()['X-Currency']).toBe('USD');
  });

  it('ignores a stored selection that is not a plausible code', async () => {
    // Local storage survives deploys and can be edited by hand. A header value
    // carrying a newline is a response-splitting attempt, and the browser would
    // reject the whole request rather than just that header.
    safeStorage.write('kala.commerce-selection',
      JSON.stringify({ marketCode: 'IN\r\nX-Evil: 1', currency: 'INR', language: null }));

    const loading = service.load();
    http.expectOne('/storefront/v1/context').flush(CONTEXT);
    await loading;

    expect(service.selectionHeaders()['X-Market']).toBeUndefined();
    expect(service.selectionHeaders()['X-Currency']).toBe('INR');
  });

  it('renders a site with no markets rather than failing', async () => {
    const loading = service.load();
    http.expectOne('/storefront/v1/context').flush(null, { status: 500, statusText: 'Server Error' });
    await loading;

    // The catalogue still works; it is the selectors that disappear.
    expect(service.resolved()).toBe(false);
    expect(service.selectionHeaders()).toEqual({});
  });
});
