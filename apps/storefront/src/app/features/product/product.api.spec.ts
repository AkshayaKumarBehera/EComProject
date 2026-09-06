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

  it('asks for the variant when one is chosen', () => {
    void api.detail('KURTI-001', 'v-teal');

    const request = http.expectOne(r => r.url === '/storefront/v1/product-details/KURTI-001');
    expect(request.request.params.get('variantId')).toBe('v-teal');
    request.flush({});
  });

  it('sends no variant parameter when nothing is chosen', () => {
    void api.detail('KURTI-001');

    // Not an empty value: `?variantId=` would reach the controller as a blank
    // UUID and fail to bind, rather than meaning "the product-level gallery".
    const request = http.expectOne('/storefront/v1/product-details/KURTI-001');
    expect(request.request.params.has('variantId')).toBe(false);
    request.flush({});
  });
});
