import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { CategoryNode, ProductPage } from './catalog.models';
import { GraphQlClient, toFilters } from './graphql.client';

/** A category's listing tiles and facets, as the category page renders them. */
const CATEGORY_PRODUCTS = `
  query CategoryProducts($category: String!, $sort: String, $page: Int, $size: Int,
                         $priceMin: Float, $priceMax: Float, $minDiscountPercent: Int,
                         $filters: [AttributeFilter!]) {
    categoryProducts(category: $category, sort: $sort, page: $page, size: $size,
                     priceMin: $priceMin, priceMax: $priceMax,
                     minDiscountPercent: $minDiscountPercent, filters: $filters) {
      items {
        id code name brandName imageUrl swatches priceFrom priceTo highestMrp
        priceVaries averageRating reviewCount
      }
      facets { code name values { code label count selected } }
      page size totalItems sort
    }
  }`;

/**
 * The storefront's catalogue client.
 *
 * <p>One place that knows the API shape. Everything downstream consumes the view
 * models in `catalog.models`, so a change to a response body stops here.
 */
@Injectable({ providedIn: 'root' })
export class CatalogApi {

  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphQlClient);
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
  async products(code: string, options: {
    sort?: string; page?: number; size?: number;
    priceMin?: number; priceMax?: number; minDiscountPercent?: number;
    filters?: Readonly<Record<string, readonly string[]>>;
  } = {}): Promise<ProductPage> {
    const { categoryProducts } = await this.graphql.request<{ categoryProducts: ProductPage }>(
      CATEGORY_PRODUCTS, {
        category: code,
        sort: options.sort ?? 'newest',
        page: options.page ?? 0,
        size: options.size ?? 24,
        priceMin: options.priceMin ?? null,
        priceMax: options.priceMax ?? null,
        minDiscountPercent: options.minDiscountPercent ?? null,
        filters: toFilters(options.filters ?? {}),
      });
    return categoryProducts;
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
