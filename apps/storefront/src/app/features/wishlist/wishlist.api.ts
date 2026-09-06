import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Wishlist, WishlistSummary } from './wishlist.models';

/**
 * Wishlist endpoints.
 *
 * <p>All under `/account`, so every call needs the bearer token the interceptor
 * attaches. The customer is never a parameter — the server takes it from the
 * token, which is what stops one account reading another's saved products.
 */
@Injectable({ providedIn: 'root' })
export class WishlistApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/account/wishlists';

  lists(): Promise<WishlistSummary[]> {
    return firstValueFrom(this.http.get<WishlistSummary[]>(this.base));
  }

  get(wishlistId: string): Promise<Wishlist> {
    return firstValueFrom(this.http.get<Wishlist>(`${this.base}/${wishlistId}`));
  }

  createList(name: string): Promise<WishlistSummary> {
    return firstValueFrom(this.http.post<WishlistSummary>(this.base, { name }));
  }

  renameList(wishlistId: string, name: string): Promise<WishlistSummary> {
    return firstValueFrom(this.http.put<WishlistSummary>(`${this.base}/${wishlistId}`, { name }));
  }

  deleteList(wishlistId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${this.base}/${wishlistId}`));
  }

  /** Saves to a specific list. */
  add(wishlistId: string, productCode: string, variantId: string | null = null): Promise<Wishlist> {
    return firstValueFrom(
      this.http.post<Wishlist>(`${this.base}/${wishlistId}/items`, { productCode, variantId }));
  }

  /** Saves to the default list — what a product page's heart button uses, with no list to choose. */
  addToDefault(productCode: string, variantId: string | null = null): Promise<Wishlist> {
    return firstValueFrom(
      this.http.post<Wishlist>(`${this.base}/default/items`, { productCode, variantId }));
  }

  remove(entryId: string): Promise<Wishlist> {
    return firstValueFrom(this.http.delete<Wishlist>(`${this.base}/items/${entryId}`));
  }

  moveEntry(entryId: string, targetWishlistId: string): Promise<Wishlist> {
    return firstValueFrom(
      this.http.post<Wishlist>(`${this.base}/items/${entryId}/move`, { targetWishlistId }));
  }

  moveToCart(entryId: string, cartId: string): Promise<Wishlist> {
    return firstValueFrom(
      this.http.post<Wishlist>(`${this.base}/items/${entryId}/move-to-cart`, { cartId }));
  }
}
