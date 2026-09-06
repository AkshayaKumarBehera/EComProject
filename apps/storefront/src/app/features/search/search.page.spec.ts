import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideLocationMocks } from '@angular/common/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { SearchPageComponent } from './search.page';
import { SearchApi, SearchResults } from './search.api';

/**
 * The results page.
 *
 * <p>Driven entirely through the URL, because that is the design: the query,
 * the sort and every ticked facet are query parameters, so a shared link
 * reproduces the page and the back button undoes a filter. A test that reached
 * into the component and set state directly would prove none of that.
 */
describe('search page', () => {

  const hit = (code: string, name: string) => ({
    productId: code, code, name, brand: 'Kalā', imageUrl: `/media/${code}.svg`,
    swatches: ['navy'], priceFrom: 1299, priceTo: 1299, highestMrp: 2199,
    priceVaries: false, rating: 4, reviewCount: 2, inStock: true,
  });

  const results = (overrides: Partial<SearchResults> = {}): SearchResults => ({
    hits: [hit('KURTA-1', 'Chikankari kurta')],
    facets: [{
      code: 'fabric', name: 'Fabric',
      values: [
        { code: 'cotton', label: 'Cotton', count: 3, selected: false },
        { code: 'linen', label: 'Linen', count: 1, selected: false },
      ],
    }],
    totalHits: 1, page: 0, size: 24, sort: 'relevance', didYouMean: null, ...overrides,
  });

  let api: { search: ReturnType<typeof vi.fn> };

  const open = async (url: string) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([{ path: ':market/search', component: SearchPageComponent }]),
        provideLocationMocks(),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: SearchApi, useValue: api },
      ],
    });
    const harness = await RouterTestingHarness.create(url);
    await harness.fixture.whenStable();
    return harness;
  };

  const el = (harness: RouterTestingHarness) =>
    harness.fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    api = { search: vi.fn(async () => results()) };
  });

  it('searches for whatever the URL asks for', async () => {
    const harness = await open('/in/search?q=kurta');

    expect(api.search).toHaveBeenCalledWith(
      expect.objectContaining({ q: 'kurta', sort: 'relevance', page: 0 }));
    expect(el(harness).querySelector('h1')?.textContent).toContain('kurta');
  });

  it('reads ticked facets out of the URL', async () => {
    await open('/in/search?q=kurta&fabric=cotton,linen&fit=relaxed');

    // The link a customer pasted has to reproduce their filters, so the URL is
    // the only place these can live.
    expect(api.search).toHaveBeenCalledWith(expect.objectContaining({
      filters: { fabric: ['cotton', 'linen'], fit: ['relaxed'] },
    }));
  });

  it('ignores parameters that are not filters', async () => {
    await open('/in/search?q=kurta&utm_source=whatsapp&page=3&size=12');

    // Tracking parameters get appended to shared links constantly. Passing one
    // through as a facet would filter on an attribute that does not exist.
    const request = api.search.mock.calls[0][0];
    expect(request.filters).toEqual({});
  });

  it('defaults to relevance, because that is what a search is for', async () => {
    await open('/in/search?q=kurta');
    expect(api.search).toHaveBeenCalledWith(expect.objectContaining({ sort: 'relevance' }));
  });

  it('puts a ticked facet in the URL rather than in component state', async () => {
    const harness = await open('/in/search?q=kurta');
    const router = TestBed.inject(Router);

    el(harness).querySelector<HTMLInputElement>('.filter-section .value input')!.click();
    await harness.fixture.whenStable();

    // Navigating is what makes the back button undo a filter.
    expect(router.url).toContain('fabric=cotton');
    expect(api.search).toHaveBeenLastCalledWith(
      expect.objectContaining({ filters: { fabric: ['cotton'] } }));
  });

  it('offers the near miss as a search when nothing matched', async () => {
    api.search.mockResolvedValue(
      results({ hits: [], totalHits: 0, didYouMean: 'Chikankari cotton kurta' }));
    const harness = await open('/in/search?q=kurtta');

    const suggestion = el(harness).querySelector<HTMLButtonElement>('.suggestion .link');
    expect(suggestion?.textContent).toContain('Chikankari cotton kurta');

    suggestion!.click();
    await harness.fixture.whenStable();
    expect(api.search).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'Chikankari cotton kurta' }));
  });

  it('says what to try when a search finds nothing', async () => {
    api.search.mockResolvedValue(results({ hits: [], totalHits: 0 }));
    const harness = await open('/in/search?q=xyzzy');

    expect(el(harness).querySelector('.empty')?.textContent)
      .toContain('could not find anything');
  });

  it('offers to clear filters rather than blaming the query', async () => {
    api.search.mockResolvedValue(results({ hits: [], totalHits: 0 }));
    const harness = await open('/in/search?q=kurta&fabric=cotton');

    // The filters emptied the page, not the search term — telling the customer
    // to rephrase would send them the wrong way.
    expect(el(harness).querySelector('.empty')?.textContent).toContain('Nothing matches those filters');
  });

  it('keeps the page usable when search is down', async () => {
    api.search.mockRejectedValue(new Error('unavailable'));
    const harness = await open('/in/search?q=kurta');

    expect(el(harness).querySelector('.empty')?.textContent).toContain('unavailable');
  });
});
