import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { PriceRange } from '../../core/catalog.models';
import { ProductListItem } from '../../core/catalog.models';

/** One size or colourway, with what is actually available in this store. */
export interface SellableVariant {
  readonly id: string;
  readonly sku: string;
  readonly axes: Record<string, string>;
  readonly available: number;
  readonly inStock: boolean;
}

export interface ProductAttribute {
  /** Stable — what a facet URL is built from. */
  readonly code: string;
  /** Localized — what the spec table shows. */
  readonly name: string;
  readonly dataType: string;
  readonly unit: string | null;
  readonly facetable: boolean;
  readonly values: readonly string[];
}

export interface MediaView {
  readonly mediaId: string;
  readonly storageKey: string;
  /** Ready to put in a src; the server knows where images are hosted. */
  readonly url: string;
  readonly format: string;
  readonly width: number | null;
  readonly height: number | null;
  readonly usage: string;
  readonly fallback: boolean;
  /** Every generated size, keyed by name — what ResponsiveMediaComponent builds a srcset from. Never build a URL from this client-side; every value here is already resolved server-side. */
  readonly variantUrls: Readonly<Record<string, string>>;
}

/** The words on the page. Summary and description may be absent. */
export interface ProductCopy {
  readonly name: string;
  readonly summary: string | null;
  readonly description: string | null;
}

/**
 * What the reviews section shows above the individual reviews.
 *
 * <p>The distribution is carried as well as the mean: four stars from two people
 * and four from four hundred are different claims, and a split of fives and ones
 * is information an average destroys.
 */
export interface RatingSummary {
  readonly average: number | null;
  readonly reviewCount: number;
  readonly distribution: Readonly<Record<string, number>>;
  /** The most common fit answer, not an average of them. */
  readonly fitVerdict: 'RUNS_SMALL' | 'TRUE_TO_SIZE' | 'RUNS_LARGE' | null;
  readonly fitResponses: number;
}

export interface ProductDetail {
  readonly product: { id: string; code: string; name: string; status: string; gender: string | null };
  readonly copy: ProductCopy | null;
  readonly breadcrumb: readonly { code: string; name: string }[];
  readonly price: PriceRange | null;
  readonly rating: RatingSummary;
  readonly variants: readonly SellableVariant[];
  readonly attributes: readonly ProductAttribute[];
  readonly gallery: readonly MediaView[];
  /**
   * Merchandiser-curated rails, one per reference type that has any.
   *
   * <p>Full listing items, so each renders as a real tile with a picture and a
   * price. The label lives here rather than on the server because it is copy.
   */
  readonly recommendations: readonly {
    readonly type: string;
    readonly products: readonly ProductListItem[];
  }[];
  readonly selectedPrice: SelectedSkuPrice | null;
}

export interface SelectedSkuPrice {
  readonly variantId: string;
  readonly listPrice: number;
  readonly sellingPrice: number;
  readonly currency: string;
  readonly savingsAmount: number;
  readonly savingsPercentage: number;
}

@Injectable({ providedIn: 'root' })
export class ProductApi {

  private readonly http = inject(HttpClient);

  /**
   * The whole page in one call.
   *
   * <p>`variantId` selects that variant's photography; the server falls back to
   * the product-level gallery when a variant has none of its own, so it is
   * always safe to ask for.
   */
  detail(code: string, variantId?: string): Promise<ProductDetail> {
    const params = variantId ? new HttpParams().set('variantId', variantId) : undefined;
    return firstValueFrom(
      this.http.get<ProductDetail>(`/storefront/v1/product-details/${code}`, { params }));
  }

  /**
   * Resolves curated tiles in one request through the same pricing domain as
   * PDP and cart. Missing keys deliberately mean "not priced in this market".
   */
  priceRanges(codes: readonly string[]): Promise<Readonly<Record<string, PriceRange>>> {
    let params = new HttpParams();
    for (const code of [...new Set(codes)]) params = params.append('code', code);
    return firstValueFrom(
      this.http.get<Readonly<Record<string, PriceRange>>>(
        '/storefront/v1/product-prices', { params }));
  }
}
