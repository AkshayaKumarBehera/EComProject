import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Facet, ProductTile } from '../../core/catalog.models';

/**
 * One result tile, served whole from the index.
 *
 * <p>Everything the grid renders is already here, so a page of results costs one
 * read rather than a price resolution and a media lookup per product.
 */
export interface SearchHit {
  readonly productId: string;
  readonly code: string;
  readonly name: string;
  readonly brand: string | null;
  readonly imageUrl: string | null;
  readonly swatches: readonly string[];
  readonly priceFrom: number;
  readonly priceTo: number;
  readonly highestMrp: number | null;
  readonly priceVaries: boolean;
  readonly rating: number | null;
  readonly reviewCount: number;
  readonly inStock: boolean;
}

export interface SearchResults {
  readonly hits: readonly SearchHit[];
  /** Counted against this same result set, so they cannot describe a different one. */
  readonly facets: readonly Facet[];
  readonly totalHits: number;
  readonly page: number;
  readonly size: number;
  readonly sort: string;
  /** A near miss when the query found nothing — a product name, not a corrected word. */
  readonly didYouMean: string | null;
}

export interface SearchRequest {
  readonly q: string;
  readonly sort: string;
  readonly page: number;
  readonly filters: Record<string, readonly string[]>;
  /** Left to the server's default for a results page; small for a type-ahead. */
  readonly size?: number;
  /** Narrows to one category — how a "similar products" rail is built. */
  readonly category?: string;
  readonly priceMin?: number;
  readonly priceMax?: number;
  readonly minDiscountPercent?: number;
}

/**
 * Maps an index hit onto the tile the shared card renders.
 *
 * <p>Shared rather than duplicated: the search results page and any rail built
 * from a search (similar products, a category preview) need the exact same
 * conversion, and two copies is how they'd quietly drift.
 */
export function hitToTile(hit: SearchHit, currency: string): ProductTile {
  return {
    code: hit.code,
    name: hit.name,
    brand: hit.brand,
    imageUrl: hit.imageUrl ?? '',
    price: {
      from: hit.priceFrom, to: hit.priceTo, highestMrp: hit.highestMrp,
      currency, varies: hit.priceVaries,
    },
    swatches: hit.swatches,
    badge: hit.inStock ? null : 'Out of stock',
    rating: hit.rating,
    reviewCount: hit.reviewCount,
  };
}

/**
 * One type-ahead candidate: a phrase drawn from the index, and what it finds.
 *
 * <p>The count matters. A suggestion leading to one product and one leading to
 * forty are different offers, and without the number they look identical.
 *
 * <p>`imageUrl` is one representative product's photo behind the phrase, not
 * the phrase's own image — a brand or category name has none of its own.
 * Null when nothing indexed behind it carries a photo.
 */
export interface Suggestion {
  readonly value: string;
  readonly hits: number;
  readonly imageUrl: string | null;
}

@Injectable({ providedIn: 'root' })
export class SearchApi {

  private readonly http = inject(HttpClient);

  /**
   * Runs a search.
   *
   * <p>Facet selections go out as their own parameters — `?fabric=cotton,linen`
   * — rather than as an encoded blob, because that URL is the thing a customer
   * pastes into a message and the server reads it back the same way.
   */
  search(request: SearchRequest): Promise<SearchResults> {
    let params = new HttpParams()
      .set('sort', request.sort)
      .set('page', request.page);

    if (request.q) params = params.set('q', request.q);
    if (request.size) params = params.set('size', request.size);
    if (request.category) params = params.set('category', request.category);
    if (request.priceMin != null) params = params.set('priceMin', request.priceMin);
    if (request.priceMax != null) params = params.set('priceMax', request.priceMax);
    if (request.minDiscountPercent != null) {
      params = params.set('minDiscountPercent', request.minDiscountPercent);
    }
    for (const [code, values] of Object.entries(request.filters)) {
      if (values.length) params = params.set(code, values.join(','));
    }

    return firstValueFrom(
      this.http.get<SearchResults>('/storefront/v1/search', { params }));
  }

  /**
   * Type-ahead candidates for a partial term.
   *
   * <p>A different endpoint from the search itself, because it answers a
   * different question. The search matches whole words, so it returns nothing
   * for "kur"; this matches on prefix and substring, which is what a customer
   * three letters into a word needs.
   */
  suggest(term: string, max = 8): Promise<Suggestion[]> {
    const params = new HttpParams().set('term', term).set('max', max);
    return firstValueFrom(
      this.http.get<Suggestion[]>('/storefront/v1/search/suggestions', { params }));
  }
}
