import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach, afterEach } from 'vitest';
import { ProductApi } from './product.api';

/**
 * The product request, at the wire.
 *
 * <p>The page's own tests stub this service, so they say nothing about the URL
 * that leaves the browser — and the URL was the defect: the server had accepted
 * `variantId` all along and the client never sent it, so every colourway showed
 * the same photograph. A stubbed collaborator cannot catch that; this can.
 */
describe('product api', () => {

  let api: ProductApi;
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
    api = TestBed.inject(ProductApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  /** The smallest product the page can render, for tests about the request itself. */
  const minimal = { data: { product: {
    product: { id: 'p1', code: 'KURTI-001', name: 'Kurti', status: 'ACTIVE', gender: null },
    copy: null, breadcrumb: [], price: null, attributes: [], recommendations: [],
    selectedPrice: null, rating: null, variants: [], gallery: [],
  } } };

  it('asks for the variant when one is chosen', () => {
    void api.detail('KURTI-001', 'v-teal');

    const request = http.expectOne('/graphql');
    expect(request.request.method).toBe('POST');
    expect(request.request.body.variables).toEqual({ code: 'KURTI-001', variantId: 'v-teal' });
    request.flush(minimal);
  });

  it('sends no variant when nothing is chosen', () => {
    void api.detail('KURTI-001');

    // Absent, not null or blank: no variant means the product-level gallery.
    const request = http.expectOne('/graphql');
    expect('variantId' in request.request.body.variables).toBe(false);
    request.flush(minimal);
  });

  it('turns name/value lists back into the lookups the page reads', async () => {
    const pending = api.detail('KURTI-001');

    http.expectOne('/graphql').flush({ data: { product: {
      product: { id: 'p1', code: 'KURTI-001', name: 'Kurti', status: 'ACTIVE', gender: null },
      copy: null, breadcrumb: [], price: null, attributes: [], recommendations: [],
      selectedPrice: null,
      rating: { average: 4, reviewCount: 2, fitVerdict: null, fitResponses: 0,
                distribution: [{ key: 5, value: 1 }, { key: 3, value: 1 }] },
      variants: [{ id: 'v1', sku: 'KURTI-001-TEAL-M', available: 3, inStock: true,
                   axes: [{ key: 'color', value: 'teal' }, { key: 'size', value: 'M' }] }],
      gallery: [{ mediaId: 'm1', storageKey: 'k', url: '/media/a.jpg', format: 'zoom', width: 1,
                  height: 1, usage: 'GALLERY', fallback: false,
                  variantUrls: [{ key: 'small', value: '/media/small/a.jpg' }] }],
    } } });

    const detail = await pending;
    expect(detail.variants[0].axes).toEqual({ color: 'teal', size: 'M' });
    expect(detail.gallery[0].variantUrls).toEqual({ small: '/media/small/a.jpg' });
    expect(detail.rating.distribution).toEqual({ 5: 1, 3: 1 });
  });

  it('rejects when the response carries errors, so the page shows its error state', async () => {
    const pending = api.detail('NOPE');

    http.expectOne('/graphql').flush({
      data: { product: null },
      errors: [{ message: 'Product NOPE not found', extensions: { classification: 'NOT_FOUND' } }],
    });

    await expect(pending).rejects.toThrow('Product NOPE not found');
  });
});
