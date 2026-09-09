/** Mirrors the backend's WishlistView.WishlistItem. */
export interface WishlistItem {
  readonly entryId: string;
  readonly productCode: string;
  readonly productName: string;
  readonly imageUrl: string | null;
  readonly variantId: string | null;
  readonly variantSku: string | null;
  readonly price: number | null;
  readonly mrp: number | null;
  readonly discountPercent: number | null;
  readonly available: boolean;
  readonly addedAt: string;
}

/** Mirrors the backend's WishlistView — one list's full contents. */
export interface Wishlist {
  readonly id: string;
  readonly name: string;
  readonly items: readonly WishlistItem[];
}

/** Mirrors the backend's WishlistService.WishlistSummary — a card, not the items behind it. */
export interface WishlistSummary {
  readonly id: string;
  readonly name: string;
  readonly defaultList: boolean;
  readonly itemCount: number;
  readonly coverImageUrl: string | null;
}
