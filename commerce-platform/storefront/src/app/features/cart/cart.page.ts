import { Component, ChangeDetectionStrategy, inject, signal, computed, afterNextRender, HostListener } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CheckoutHeaderComponent } from '../../shared/checkout-header/checkout-header';
import { TrustFooterComponent } from '../../shared/trust-footer/trust-footer';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import { CartStore } from './cart.store';
import { CartLine } from './cart.models';
import { AuthStore } from '../user/auth.store';
import { WishlistStore } from '../wishlist/wishlist.store';
import { CheckoutStore } from '../checkout/checkout.store';
import { WishlistSummary } from '../wishlist/wishlist.models';

/**
 * The shopping bag.
 *
 * <p>Client-rendered: a cart is per-browser, changes on every interaction, and
 * is of no use to a crawler.
 *
 * <p>It wears the checkout chrome rather than the site header. The bag is the
 * first step of the funnel, and a mega-menu at the top of it is an exit.
 *
 * <p>Nothing on this page adds up numbers. Every quantity change replaces the
 * cart with what the server returned, so the total shown is always the total
 * that would be charged — which is the same rule the backend enforces by
 * refusing client-supplied prices.
 */
@Component({
  selector: 'app-cart-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, CheckoutHeaderComponent, TrustFooterComponent],
  templateUrl: './cart.page.html',
  styleUrl: './cart.page.scss',
})
export class CartPageComponent {

  protected readonly store = inject(CartStore);
  protected readonly auth = inject(AuthStore);
  protected readonly wishlist = inject(WishlistStore);
  private readonly context = inject(StoreContextService);
  private readonly checkout = inject(CheckoutStore);

  protected readonly cart = this.store.cart;

  /** Offered only when the server says it is available for this shopper and store. */
  protected readonly expressAvailable = computed(() => this.checkout.express()?.available === true);


  // Which line's "save to wishlist" popover is open, if any.
  protected readonly saveMenuOpenFor = signal<string | null>(null);
  protected readonly creatingListFor = signal<string | null>(null);
  protected readonly movingToWishlistId = signal<string | null>(null);
  protected newListName = '';

  /** The quote for the chosen mode — where the arrival date comes from. */
  protected readonly delivery = computed(() => {
    const code = this.store.cart()?.deliveryModeCode;
    const options = this.store.deliveryOptions();
    return options.find(o => o.code === code) ?? options[0] ?? null;
  });

  /**
   * The struck-through "was" for delivery, and only when it is a real saving.
   * A mode that is free for every order has nothing to strike, and inventing a
   * crossed-out number there would be a fake discount.
   */
  protected readonly deliveryWas = computed(() => {
    const quote = this.delivery();
    return quote && quote.free && quote.baseCost > 0 ? quote.baseCost : null;
  });

  constructor() {
    afterNextRender(async () => {
      await this.store.restore();
      await this.store.loadOptions();
      if (this.auth.isSignedIn()) void this.wishlist.loadLists();
      // Asked of the server, which alone knows if the store offers it and whether
      // this shopper's default addresses make it possible.
      void this.checkout.loadExpress();
    });
  }

  /** Escape closes the save-to-wishlist popover, wherever focus is. */
  @HostListener('document:keydown.escape')
  protected onEscapeKey(): void {
    this.closeSaveMenu();
  }

  /** A popover closes on an outside click, the same as any menu would. */
  @HostListener('document:click', ['$event'])
  protected onDocumentClick(event: MouseEvent): void {
    if (!this.saveMenuOpenFor()) return;
    if (!(event.target as HTMLElement).closest('.save-wrap')) this.closeSaveMenu();
  }

  protected async increase(line: CartLine): Promise<void> {
    if (await this.store.setQuantity(line.variantId, line.quantity + 1)) {
      // Delivery is banded by order value, so crossing a threshold changes the
      // options as well as the total.
      await this.store.loadOptions();
    }
  }

  protected async decrease(line: CartLine): Promise<void> {
    // Zero removes the line, which is what the backend does with it too.
    if (await this.store.setQuantity(line.variantId, line.quantity - 1)) {
      await this.store.loadOptions();
    }
  }

  protected async remove(line: CartLine): Promise<void> {
    if (await this.store.remove(line.variantId)) await this.store.loadOptions();
  }

  // ------------------------------------------------------- save to wishlist

  protected readonly wishlists = this.wishlist.lists;

  /** Opens the "save to…" picker rather than the sign-in-required action of adding straight to a default list. */
  protected toggleSaveMenu(line: CartLine): void {
    if (!this.auth.isSignedIn()) {
      location.href = this.context.path('sign-in');
      return;
    }
    this.creatingListFor.set(null);
    this.saveMenuOpenFor.set(this.saveMenuOpenFor() === line.entryId ? null : line.entryId);
  }

  protected closeSaveMenu(): void {
    this.saveMenuOpenFor.set(null);
    this.creatingListFor.set(null);
  }

  /**
   * Saves the line to a chosen list, then takes it out of the bag — the same
   * "move", not "copy", semantics the wishlist's own "Move to bag" uses in
   * the other direction.
   */
  protected async saveToList(line: CartLine, list: WishlistSummary): Promise<void> {
    if (!line.productCode || this.movingToWishlistId()) return;
    this.movingToWishlistId.set(line.entryId);
    const saved = await this.wishlist.addToList(list.id, line.productCode, line.variantId);
    if (saved) await this.remove(line);
    this.movingToWishlistId.set(null);
    this.closeSaveMenu();
  }

  protected startCreateList(line: CartLine): void {
    this.newListName = '';
    this.creatingListFor.set(line.entryId);
  }

  protected async submitCreateList(line: CartLine): Promise<void> {
    const name = this.newListName.trim();
    if (!name) return;
    const created = await this.wishlist.createList(name);
    if (created) await this.saveToList(line, created);
  }

  protected async chooseDelivery(code: string): Promise<void> {
    await this.store.chooseDelivery(code);
  }

  protected async choosePayment(method: string): Promise<void> {
    await this.store.choosePayment(method);
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected label(code: string): string {
    return code.replace(/[-_]/g, ' ').replace(/^./, c => c.toUpperCase());
  }

  protected paymentLabel(method: string): string {
    return method === 'COD' ? 'Cash on delivery' : 'Pay online';
  }

  protected arrivesOn(iso: string): string {
    return new Date(iso + 'T00:00:00').toLocaleDateString(this.context.locale(),
      { day: 'numeric', month: 'short' });
  }

  /**
   * The name the server resolved for this line, or — for the rare variant the
   * catalogue can no longer find — a readable fallback built from the SKU
   * rather than a blank heading.
   */
  protected displayName(line: CartLine): string {
    return line.name
      ?? line.sku.replace(/-/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
  }

  protected path(page: string): string {
    return this.context.path(page);
  }

  /**
   * The product page for this line.
   *
   * <p>Routed on the style code, not `line.sku` — a variant SKU carries the
   * colourway suffix (`SAREE-ZARI-063-RED`), which is a different string from
   * the style the product page resolves (`SAREE-ZARI-063`) and 404s. Falling
   * back to the SKU when the code is missing does not fix that case, but it is
   * the same failure the page already had rather than a new, worse one.
   */
  protected productHref(line: CartLine): string {
    return this.path('p/' + (line.productCode ?? line.sku));
  }
}
