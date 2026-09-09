import { Component, ChangeDetectionStrategy, inject, signal, afterNextRender } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { AuthStore } from '../user/auth.store';
import { WishlistStore } from './wishlist.store';
import { formatMoney } from '../../core/money';
import { WishlistItem, WishlistSummary } from './wishlist.models';

/**
 * Saved products, organized into named lists.
 *
 * <p>Loads only in the browser: everything here is per-customer, so it is
 * neither prerenderable nor useful to a crawler, and the bearer token lives in
 * `localStorage` which does not exist on the server.
 *
 * <p>Two views in one page rather than two routes — cards, then one list's
 * items — because a customer moving items between lists needs both close at
 * hand, and a route change would lose the "move to…" picker's context for no
 * benefit a crawler could use anyway.
 */
@Component({
  selector: 'app-wishlist-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, SiteHeaderComponent, SiteFooterComponent],
  templateUrl: './wishlist.page.html',
  styleUrl: './wishlist.page.scss',
})
export class WishlistPageComponent {

  protected readonly store = inject(WishlistStore);
  protected readonly auth = inject(AuthStore);
  protected readonly context = inject(StoreContextService);
  protected readonly skeletons = Array.from({ length: 4 }, (_, i) => i);

  protected readonly creating = signal(false);
  protected newListName = '';

  protected readonly renamingId = signal<string | null>(null);
  protected renameValue = '';

  // The item currently choosing a destination list, if any.
  protected readonly movingEntryId = signal<string | null>(null);
  // The item currently being moved to the bag, so its button can show it's busy.
  protected readonly movingToCartId = signal<string | null>(null);

  constructor() {
    afterNextRender(() => { if (this.auth.isSignedIn()) void this.store.loadLists(); });
  }

  protected reload(): void { void this.store.loadLists(); }
  protected retryOpen(): void { void this.store.retryOpen(); }

  protected open(list: WishlistSummary): void {
    void this.store.open(list.id);
  }

  protected backToLists(): void {
    this.store.closeActive();
  }

  protected startCreate(): void {
    this.newListName = '';
    this.creating.set(true);
  }

  protected cancelCreate(): void {
    this.creating.set(false);
  }

  protected async submitCreate(): Promise<void> {
    const name = this.newListName.trim();
    if (!name) return;
    if (await this.store.createList(name)) this.creating.set(false);
  }

  protected startRename(list: WishlistSummary, event: Event): void {
    event.stopPropagation();
    this.renameValue = list.name;
    this.renamingId.set(list.id);
  }

  protected cancelRename(event?: Event): void {
    event?.stopPropagation();
    this.renamingId.set(null);
  }

  protected async submitRename(list: WishlistSummary, event: Event): Promise<void> {
    event.stopPropagation();
    const name = this.renameValue.trim();
    if (!name) return;
    if (await this.store.renameList(list.id, name)) this.renamingId.set(null);
  }

  protected async deleteList(list: WishlistSummary, event: Event): Promise<void> {
    event.stopPropagation();
    if (!confirm(`Delete "${list.name}"? This removes everything saved to it.`)) return;
    void this.store.deleteList(list.id);
  }

  protected remove(item: WishlistItem): void {
    void this.store.remove(item.entryId);
  }

  protected startMove(item: WishlistItem): void {
    this.movingEntryId.set(this.movingEntryId() === item.entryId ? null : item.entryId);
  }

  protected async moveTo(item: WishlistItem, targetWishlistId: string): Promise<void> {
    if (await this.store.moveEntry(item.entryId, targetWishlistId)) this.movingEntryId.set(null);
  }

  protected async moveToCart(item: WishlistItem): Promise<void> {
    if (this.movingToCartId()) return;
    this.movingToCartId.set(item.entryId);
    await this.store.moveToCart(item.entryId);
    this.movingToCartId.set(null);
  }

  /** Every other list an item on the open list could move to. */
  protected otherLists(): readonly WishlistSummary[] {
    const activeId = this.store.active()?.id;
    return this.store.lists().filter(l => l.id !== activeId);
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected productHref(item: WishlistItem): string {
    return `/${this.context.market().urlPrefix}/p/${item.productCode}`;
  }
}
