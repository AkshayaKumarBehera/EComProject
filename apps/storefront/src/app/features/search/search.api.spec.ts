import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach, afterEach } from 'vitest';
import { SearchApi } from './search.api';

/**
 * The search request, at the wire.
 *
 * <p>The URL is the contract here in a way it usually is not: the server reads
 * facet selections as ordinary query parameters, and that same URL is what a
 * customer pastes into a message. Encoding the filters any other way would work
 * against a stub and fail against the server.
 */
describe('search api', () => {

  let api: SearchApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    api = TestBed.inject(SearchApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends each facet as its own parameter, values comma-joined', () => {
    void api.search({
      q: 'kurta', sort: 'relevance', page: 0,
      filters: { fabric: ['cotton', 'linen'], fit: ['relaxed'] },
    });

    const request = http.expectOne(r => r.url === '/storefront/v1/search');
    expect(request.request.params.get('fabric')).toBe('cotton,linen');
    expect(request.request.params.get('fit')).toBe('relaxed');
    expect(request.request.params.get('q')).toBe('kurta');
    expect(request.request.params.get('sort')).toBe('relevance');
    request.flush({});
  });

  it('omits an empty query rather than searching for nothing', () => {
    // Browsing the facets with no search term is a legitimate request; `q=`
    // would be a search for the empty string, which is a different question.
    void api.search({ q: '', sort: 'relevance', page: 0, filters: {} });

    const request = http.expectOne(r => r.url === '/storefront/v1/search');
    expect(request.request.params.has('q')).toBe(false);
    request.flush({});
  });

  it('drops a facet whose values were all unticked', () => {
    void api.search({ q: 'kurta', sort: 'relevance', page: 0, filters: { fabric: [] } });

    const request = http.expectOne(r => r.url === '/storefront/v1/search');
    expect(request.request.params.has('fabric')).toBe(false);
    request.flush({});
  });

  it('asks the suggestions endpoint, not the search one', () => {
    void api.suggest('kur', 8);

    // A different question needs the other endpoint: the search matches whole
    // words and would answer "kur" with nothing at all.
    const request = http.expectOne(r => r.url === '/storefront/v1/search/suggestions');
    expect(request.request.params.get('term')).toBe('kur');
    expect(request.request.params.get('max')).toBe('8');
    request.flush([]);
  });

  it('asks for the page it was given', () => {
    void api.search({ q: 'kurta', sort: 'price_asc', page: 2, filters: {} });

    const request = http.expectOne(r => r.url === '/storefront/v1/search');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('sort')).toBe('price_asc');
    request.flush({});
  });
});
