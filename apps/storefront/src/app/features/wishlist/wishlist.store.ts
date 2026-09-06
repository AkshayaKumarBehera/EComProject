import { Injectable, inject, signal, computed } from '@angular/core';
import { WishlistApi } from './wishlist.api';
import { Wishlist, WishlistItem, WishlistSummary } from './wishlist.models';
import { CartStore } from '../cart/cart.store';

/**
 * Wishlist state, as a signal store.
 *
 * <p>Two things are tracked independently, because they're read by different
 * pages for different reasons. `lists` is every named list as a card — what
 * the wishlist page's overview shows. `active`/`openId` is one list's full
 * contents — what the wishlist page shows once a card is opened. A product
 * page's heart button needs neither: it only ever saves to and checks the
 * default list, so that state (`saved`) is tracked separately from whatever
 * list a customer happens to have open on the wishlist page at the same time.
 *
 * <p>`openId` is kept apart from `active` on purpose: `openId` is set the
 * moment a card is opened and `active` only once the fetch succeeds, so a
 * failed load can still show "try again" for the right list instead of
 * falling back to the cards view because there's technically no active list.
 */
@Injectable({ providedIn: 'root' })
export class WishlistStore {

  private readonly api = inject(WishlistApi);
  private readonly cartStore = inject(CartStore);

  private readonly _lists = signal<readonly WishlistSummary[]>([]);
  private readonly _listsStatus = signal<'idle' | 'loading' | 'error'>('idle');
  private readonly _openId = signal<string | null>(null);
  private readonly _active = signal<Wishlist | null>(null);
  private readonly _activeStatus = signal<'idle' | 'loading' | 'error'>('idle');
  private readonly _defaultItems = signal<readonly WishlistItem[]>([]);
  private readonly _error = signal<string | null>(null);

  readonly lists = this._lists.asReadonly();
  readonly listsStatus = this._listsStatus.asReadonly();
  readonly openId = this._openId.asReadonly();
  readonly active = this._active.asReadonly();
  readonly activeStatus = this._activeStatus.asReadonly();
  readonly error = this._error.asReadonly();

  /** True when this exact product+size is already saved to the default list — drives the filled heart. */
  readonly saved = computed(() => {
    const keys = new Set(this._defaultItems().map(i => `${i.productCode}:${i.variantId ?? ''}`));
    return (productCode: string, variantId: string | null = null) =>
      keys.has(`${productCode}:${variantId ?? ''}`);
  });

  async loadLists(): Promise<void> {
    this._listsStatus.set('loading');
    try {
      this._lists.set(await this.api.lists());
      this._listsStatus.set('idle');
    } catch {
      this._listsStatus.set('error');
    }
  }

  /**
   * Loads the default list's items for the heart-button check only. Failures
   * are silent — a heart icon that fails to fill is not worth a page error
   * on every product a customer looks at.
   */
  async loadDefault(): Promise<void> {
    try {
      const lists = await this.api.lists();
      const defaultList = lists.find(l => l.defaultList);
      if (!defaultList) return;
      this._defaultItems.set((await this.api.get(defaultList.id)).items);
    } catch { /* the heart just stays unfilled */ }
  }

  async open(wishlistId: string): Promise<void> {
    this._openId.set(wishlistId);
    this._active.set(null);
    this._activeStatus.set('loading');
    try {
      this._active.set(await this.api.get(wishlistId));
      this._activeStatus.set('idle');
    } catch {
      this._activeStatus.set('error');
    }
  }

  /** Retries whichever list is open after a failed load. */
  async retryOpen(): Promise<void> {
    const id = this._openId();
    if (id) await this.open(id);
  }

  closeActive(): void {
    this._openId.set(null);
    this._active.set(null);
  }

  /** Returns the created list — so a caller like the product page's save picker can save straight into it. */
  async createList(name: string): Promise<WishlistSummary | null> {
    this._error.set(null);
    try {
      const created = await this.api.createList(name);
      await this.loadLists();
      return created;
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this._error.set(problem?.error?.detail ?? 'That did not work.');
      return null;
    }
  }

  async renameList(wishlistId: string, name: string): Promise<boolean> {
    return this.mutate(async () => {
      await this.api.renameList(wishlistId, name);
      await this.loadLists();
      if (this._openId() === wishlistId) await this.open(wishlistId);
    });
  }

  async deleteList(wishlistId: string): Promise<boolean> {
    return this.mutate(async () => {
      await this.api.deleteList(wishlistId);
      await this.loadLists();
      if (this._openId() === wishlistId) this.closeActive();
    });
  }

  /** Saves to the default list — what a product page's heart button uses; it knows nothing about named lists. */
  async add(productCode: string, variantId: string | null = null): Promise<void> {
    try {
      this._defaultItems.set((await this.api.addToDefault(productCode, variantId)).items);
    } catch { /* the heart just doesn't fill; nothing else on the page depends on this */ }
  }

  /**
   * Flips a product's default-list membership — what a heart button anywhere
   * that only ever shows one state (saved or not) uses, on a listing page
   * where there is no "open list" to remove from the way the wishlist page's
   * own remove button has. Looked up against `_defaultItems` rather than
   * calling `remove` blind, because removing needs the entry's own id, not
   * the product code the button actually knows.
   */
  async toggleDefault(productCode: string, variantId: string | null = null): Promise<void> {
    const key = `${productCode}:${variantId ?? ''}`;
    const existing = this._defaultItems().find(item => `${item.productCode}:${item.variantId ?? ''}` === key);
    if (!existing) { await this.add(productCode, variantId); return; }
    try {
      await this.api.remove(existing.entryId);
      this._defaultItems.update(items => items.filter(item => item.entryId !== existing.entryId));
    } catch { /* the heart just stays filled; nothing else on the page depends on this */ }
  }

  /** Saves to a chosen list — the wishlist page's own "add to this list" flow. */
  async addToList(wishlistId: string, productCode: string, variantId: string | null = null
  ): Promise<boolean> {
    return this.mutate(async () => {
      const updated = await this.api.add(wishlistId, productCode, variantId);
      if (this._openId() === wishlistId) this._active.set(updated);
      await this.loadLists();
    });
  }

  async remove(entryId: string): Promise<boolean> {
    return this.mutate(async () => {
      this._active.set(await this.api.remove(entryId));
      await this.loadLists();
    });
  }

  async moveEntry(entryId: string, targetWishlistId: string): Promise<boolean> {
    return this.mutate(async () => {
      this._active.set(await this.api.moveEntry(entryId, targetWishlistId));
      await this.loadLists();
    });
  }

  /**
   * Moves a saved item into the cart. Resolves the cart id through
   * `CartStore.withActiveCartId` rather than taking one as a parameter — a
   * cart id kept from before an order was placed is no longer active, and
   * this recovers from that by starting a fresh cart, the same as the "add
   * to bag" button elsewhere does.
   */
  async moveToCart(entryId: string): Promise<boolean> {
    return this.mutate(async () => {
      const updated = await this.cartStore.withActiveCartId(
        cartId => this.api.moveToCart(entryId, cartId));
      if (!updated) throw new Error('No cart is available right now.');
      this._active.set(updated);
      await this.loadLists();
      // The header's bag badge reads CartStore's own signal, which has no way
      // to know an item just arrived by a path other than its own add().
      await this.cartStore.restore();
    });
  }

  private async mutate(operation: () => Promise<void>): Promise<boolean> {
    this._error.set(null);
    try {
      await operation();
      return true;
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this._error.set(problem?.error?.detail ?? 'That did not work.');
      return false;
    }
  }
}
