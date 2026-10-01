/**
 * View models for the storefront.
 *
 * <p>Deliberately not the backend's DTOs. A tile needs a name, an image and a
 * price; `ProductSummary` from the catalog API carries none of the three. That
 * gap is real and is recorded in the home page's data service — modelling the
 * view honestly here keeps the gap visible instead of letting the UI quietly
 * shrink to whatever the API happens to return.
 */

export interface PriceRange {
  readonly from: number;
  readonly to: number;
  readonly highestMrp: number | null;
  /** ISO code, so a formatter never has to guess from the market. */
  readonly currency: string;
  /** True when SKUs in the style are priced differently — renders as "from ₹X". */
  readonly varies: boolean;
}

export interface ProductTile {
  readonly code: string;
  readonly name: string;
  readonly brand: string | null;
  readonly imageUrl: string;
  readonly price: PriceRange;
  /** Colourway swatches; fashion shoppers scan for colour before anything else. */
  readonly swatches: readonly string[];
  readonly badge: string | null;
  readonly rating: number | null;
  readonly reviewCount: number;
}

export interface CategoryTile {
  readonly code: string;
  readonly name: string;
  readonly imageUrl: string;
}

export interface HeroSlide {
  readonly headline: string;
  readonly subhead: string;
  readonly ctaLabel: string;
  readonly ctaHref: string;
  readonly imageUrl: string;
  readonly align: 'left' | 'right';
}

export interface ProductRail {
  readonly title: string;
  readonly subtitle: string | null;
  readonly viewAllHref: string;
  readonly products: readonly ProductTile[];
}

/** One node of the navigation tree, mirroring the backend's CategoryNode. */
export interface CategoryNode {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  /** The route taken to reach this node — what breadcrumbs and canonical URLs need. */
  readonly path: string;
  readonly productCount: number;
  readonly children: readonly CategoryNode[];
}

/** A listing tile as the backend returns it. */
export interface ProductListItem {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly brandName: string | null;
  /** Ready to put in a src. The server owns CDN layout; the client never builds one. */
  readonly imageUrl: string | null;
  readonly swatches: readonly string[];
  readonly priceFrom: number;
  readonly priceTo: number;
  readonly highestMrp: number | null;
  readonly priceVaries: boolean;
  readonly averageRating: number | null;
  readonly reviewCount: number;
}

/** One filterable attribute with its values and how many products carry each. */
export interface Facet {
  readonly code: string;
  readonly name: string;
  readonly values: readonly FacetValue[];
}

export interface FacetValue {
  readonly code: string;
  readonly label: string;
  readonly count: number;
  readonly selected: boolean;
}

export interface ProductPage {
  readonly items: readonly ProductListItem[];
  readonly facets: readonly Facet[];
  readonly page: number;
  readonly size: number;
  readonly totalItems: number;
  readonly sort: string;
}

/**
 * A listing item as the tile every rail and grid renders.
 *
 * <p>Shared rather than copied into each caller: the listing grid and the
 * "recently viewed" rail show the same product the same way, and two mappers
 * would eventually disagree about which price field wins.
 *
 * <p>{@code currency} comes from the caller's current commerce context, which
 * is safe only because the server resolved these amounts in that same currency.
 * It is a label for a figure already denominated correctly — never a conversion.
 */
export function productListItemToTile(item: ProductListItem, currency: string): ProductTile {
  return {
    code: item.code,
    name: item.name,
    brand: item.brandName,
    imageUrl: item.imageUrl ?? '',
    price: {
      from: item.priceFrom, to: item.priceTo, highestMrp: item.highestMrp,
      currency, varies: item.priceVaries,
    },
    swatches: item.swatches,
    badge: null,
    rating: item.averageRating,
    reviewCount: item.reviewCount,
  };
}
