import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach, afterEach } from 'vitest';
import { SearchApi } from './search.api';

/**
 * The search request, at the wire.
 *
 * <p>Search goes to the GraphQL API with facet selections as an `AttributeFilter`
 * list. The page's own URL still carries them as readable query parameters for a
 * customer to share; this is the request behind it.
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

  it('sends each facet as a filter with its ticked values', () => {
    void api.search({
      q: 'kurta', sort: 'relevance', page: 0,
      filters: { fabric: ['cotton', 'linen'], fit: ['relaxed'] },
    });

    const request = http.expectOne('/graphql');
    const variables = request.request.body.variables;
    expect(variables.filters).toEqual([
      { code: 'fabric', values: ['cotton', 'linen'] },
      { code: 'fit', values: ['relaxed'] },
    ]);
    expect(variables.text).toBe('kurta');
    expect(variables.sort).toBe('relevance');
    request.flush({ data: { search: {} } });
  });

  it('sends no search text for an empty query rather than searching for nothing', () => {
    // Browsing the facets with no search term is a legitimate request; a search
    // for the empty string is a different question.
    void api.search({ q: '', sort: 'relevance', page: 0, filters: {} });

    const request = http.expectOne('/graphql');
    expect(request.request.body.variables.text).toBeNull();
    request.flush({ data: { search: {} } });
  });

  it('drops a facet whose values were all unticked', () => {
    void api.search({ q: 'kurta', sort: 'relevance', page: 0, filters: { fabric: [] } });

    const request = http.expectOne('/graphql');
    expect(request.request.body.variables.filters).toEqual([]);
    request.flush({ data: { search: {} } });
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

    const request = http.expectOne('/graphql');
    expect(request.request.body.variables.page).toBe(2);
    expect(request.request.body.variables.sort).toBe('price_asc');
    request.flush({ data: { search: {} } });
  });
});
