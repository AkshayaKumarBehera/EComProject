import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { CategoryNode, ProductPage } from './catalog.models';

/**
 * The storefront's catalogue client.
 *
 * <p>One place that knows the API shape. Everything downstream consumes the view
 * models in `catalog.models`, so a change to a response body stops here.
 */
@Injectable({ providedIn: 'root' })
export class CatalogApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/storefront/v1';

  /**
   * The navigation tree, fetched once.
   *
   * <p>Cached for the lifetime of the app: the taxonomy changes when a
   * merchandiser edits it, not between page views, and re-fetching it on every
   * navigation would put a request in front of every menu open.
   */
  private readonly navigationCache = signal<CategoryNode[] | null>(null);

  async navigation(): Promise<CategoryNode[]> {
    const cached = this.navigationCache();
    if (cached) return cached;

    const tree = await firstValueFrom(
      this.http.get<CategoryNode[]>(`${this.base}/navigation`));
    this.navigationCache.set(tree);
    return tree;
  }

  category(code: string): Promise<CategoryNode> {
    return firstValueFrom(this.http.get<CategoryNode>(`${this.base}/categories/${code}`));
  }

  breadcrumb(code: string): Promise<CategoryNode[]> {
    return firstValueFrom(
      this.http.get<CategoryNode[]>(`${this.base}/categories/${code}/breadcrumb`));
  }

  /**
   * A page of a category's products, optionally narrowed.
   *
   * <p>Facet selections go out as their own parameters — `?fabric=cotton,linen`
   * — because that URL is the thing a customer copies into a message. A packed
   * `filter=` blob would work equally well for the server and be unreadable to
   * everyone else.
   */
  products(code: string, options: {
    sort?: string; page?: number; size?: number;
    priceMin?: number; priceMax?: number; minDiscountPercent?: number;
    filters?: Readonly<Record<string, readonly string[]>>;
  } = {}): Promise<ProductPage> {
    let params = new HttpParams()
      .set('sort', options.sort ?? 'newest')
      .set('page', String(options.page ?? 0))
      .set('size', String(options.size ?? 24));

    if (options.priceMin != null) params = params.set('priceMin', options.priceMin);
    if (options.priceMax != null) params = params.set('priceMax', options.priceMax);
    if (options.minDiscountPercent != null) {
      params = params.set('minDiscountPercent', options.minDiscountPercent);
    }

    for (const [code, values] of Object.entries(options.filters ?? {})) {
      if (values.length) params = params.set(code, values.join(','));
    }

    return firstValueFrom(
      this.http.get<ProductPage>(`${this.base}/categories/${code}/products`, { params }));
  }

  /**
   * Tiles for products named by code, priced for the current market.
   *
   * <p>What a rail built from browser-remembered codes calls. The browser knows
   * which products the shopper looked at; only the server knows what they cost
   * here and now.
   */
  async byCodes(codes: readonly string[]): Promise<ProductPage> {
    if (!codes.length) {
      return { items: [], facets: [], page: 0, size: 0, totalItems: 0, sort: 'relevance' } as ProductPage;
    }
    const params = new HttpParams().set('codes', codes.join(','));
    return firstValueFrom(this.http.get<ProductPage>(`${this.base}/products`, { params }));
  }
}
