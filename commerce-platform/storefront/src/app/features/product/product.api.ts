import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { PriceRange } from '../../core/catalog.models';
import { ProductListItem } from '../../core/catalog.models';
import { GraphQlClient, toRecord } from '../../core/graphql.client';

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

/** The product page in one GraphQL query: only the fields the page renders. */
const PRODUCT_DETAIL = `
  query ProductDetail($code: String!, $variantId: ID) {
    product(code: $code, variantId: $variantId) {
      product { id code name status gender }
      copy { name summary description }
      breadcrumb { code name }
      price { from to highestMrp currency varies }
      rating {
        average reviewCount fitVerdict fitResponses
        distribution { key: stars value: count }
      }
      variants { id sku available inStock axes: options { key: name value } }
      attributes { code name dataType unit facetable values }
      gallery {
        mediaId storageKey url format width height usage fallback
        variantUrls { key: size value: url }
      }
      recommendations {
        type
        products {
          id code name brandName imageUrl swatches priceFrom priceTo highestMrp
          priceVaries averageRating reviewCount
        }
      }
      selectedPrice { variantId listPrice sellingPrice currency savingsAmount savingsPercentage }
    }
  }`;

type Pairs<V> = readonly { key: string; value: V }[];

/** The query's result before the name/value lists are turned back into objects. */
type ProductDetailWire = Omit<ProductDetail, 'variants' | 'gallery' | 'rating'> & {
  variants: (Omit<SellableVariant, 'axes'> & { axes: Pairs<string> })[];
  gallery: (Omit<MediaView, 'variantUrls'> & { variantUrls: Pairs<string> })[];
  rating: (Omit<RatingSummary, 'distribution'> & { distribution: Pairs<number> }) | null;
};

@Injectable({ providedIn: 'root' })
export class ProductApi {

  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphQlClient);

  async detail(code: string, variantId?: string): Promise<ProductDetail> {
    // The variant is sent only when one is chosen: it selects that colourway's
    // photographs and exact price, and leaving it out means the product-level view.
    const variables: Record<string, unknown> = { code };
    if (variantId) variables['variantId'] = variantId;
    const { product } = await this.graphql.request<{ product: ProductDetailWire | null }>(
      PRODUCT_DETAIL, variables);
    if (!product) throw new Error(`Product ${code} not found`);
    return {
      ...product,
      variants: product.variants.map(v => ({ ...v, axes: toRecord(v.axes) })),
      gallery: product.gallery.map(g => ({ ...g, variantUrls: toRecord(g.variantUrls) })),
      rating: product.rating
        ? { ...product.rating, distribution: toRecord(product.rating.distribution) }
        : { average: null, reviewCount: 0, distribution: {}, fitVerdict: null, fitResponses: 0 },
    } as ProductDetail;
  }

  priceRanges(codes: readonly string[]): Promise<Readonly<Record<string, PriceRange>>> {
    let params = new HttpParams();
    for (const code of [...new Set(codes)]) params = params.append('code', code);
    return firstValueFrom(
      this.http.get<Readonly<Record<string, PriceRange>>>(
        '/storefront/v1/product-prices', { params }));
  }
}
