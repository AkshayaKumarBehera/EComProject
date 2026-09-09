/**
 * The one storefront view-model type this app still needs.
 *
 * <p>`product.api.ts` (the "look up this product" preview inside the Catalog,
 * Prices, and Stock admin pages) was carried over from the storefront as-is,
 * and its `ProductDetail` shape carries a `PriceRange`. Only that one type is
 * duplicated here — the rest of the storefront's `catalog.models.ts`
 * (`ProductTile`, `HeroSlide`, `ProductRail`, ...) is presentation-layer
 * vocabulary this app has no use for.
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
