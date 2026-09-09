import { Injectable, inject, signal, computed, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../../core/safe-storage';
import { CartApi } from './cart.api';
import { Cart, DeliveryOption, PaymentMethodOption } from './cart.models';

/**
 * The current cart.
 *
 * <p>The cart id is kept in `localStorage` so a guest keeps their bag across a
 * reload — carts belong to a browser before they belong to an account, and
 * losing one on refresh is the most avoidable way to lose a sale.
 *
 * <p>Totals are never computed here. Every mutation replaces the whole cart with
 * what the server returned, so what the customer sees is always what would be
 * charged.
 */
@Injectable({ providedIn: 'root' })
export class CartStore {

  private static readonly KEY = 'kala.cart';

  private readonly api = inject(CartApi);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  private readonly _cart = signal<Cart | null>(null);
  private readonly _status = signal<'idle' | 'loading' | 'error'>('idle');
  private readonly _error = signal<string | null>(null);
  private readonly _deliveryOptions = signal<readonly DeliveryOption[]>([]);
  private readonly _paymentOptions = signal<readonly PaymentMethodOption[]>([]);

  readonly cart = this._cart.asReadonly();
  readonly status = this._status.asReadonly();
  readonly error = this._error.asReadonly();
  readonly deliveryOptions = this._deliveryOptions.asReadonly();
  readonly paymentOptions = this._paymentOptions.asReadonly();

  readonly lines = computed(() => this._cart()?.lines ?? []);
  readonly itemCount = computed(() =>
    this.lines().reduce((total, line) => total + line.quantity, 0));
  readonly isEmpty = computed(() => this.lines().length === 0);

  /** Loads the stored cart, if this browser has one. */
  async restore(): Promise<void> {
    const id = this.storedId();
    if (!id) return;
    await this.run(() => this.api.get(id), false);
    // A cart that has been ordered or cleaned up is gone; forget it rather than
    // showing the customer an error they cannot act on.
    if (this._status() === 'error') this.forget();
  }

  async add(variantId: string, quantity = 1): Promise<boolean> {
    this._status.set('loading');
    this._error.set(null);
    try {
      const cart = await this.withActiveCartId(id => this.api.add(id, variantId, quantity));
      if (!cart) { this._status.set('error'); return false; }
      this._cart.set(cart);
      this.store(cart.id);
      this._status.set('idle');
      return true;
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this._error.set(problem?.error?.detail ?? 'That did not work.');
      this._status.set('error');
      return false;
    }
  }

  async setQuantity(variantId: string, quantity: number): Promise<boolean> {
    const id = this._cart()?.id;
    return id ? this.run(() => this.api.updateQuantity(id, variantId, quantity)) : false;
  }

  async remove(variantId: string): Promise<boolean> {
    const id = this._cart()?.id;
    return id ? this.run(() => this.api.removeEntry(id, variantId)) : false;
  }

  async chooseDelivery(code: string): Promise<boolean> {
    const id = this._cart()?.id;
    return id ? this.run(() => this.api.setDeliveryMode(id, code)) : false;
  }

  async choosePayment(method: string): Promise<boolean> {
    const id = this._cart()?.id;
    return id ? this.run(() => this.api.setPaymentMethod(id, method)) : false;
  }

  async loadOptions(): Promise<void> {
    const id = this._cart()?.id;
    if (!id) return;
    // Settled, not all: a missing payment list must not blank the delivery list.
    const [delivery, payment] = await Promise.allSettled([
      this.api.deliveryOptions(id), this.api.paymentOptions(id),
    ]);
    if (delivery.status === 'fulfilled') this._deliveryOptions.set(delivery.value);
    if (payment.status === 'fulfilled') this._paymentOptions.set(payment.value);
  }

  /** The current cart's id, creating one first if this browser has none yet — what any "add to bag" action outside this store (e.g. the wishlist's "move to bag") needs before it can call the cart API directly. */
  async ensureCartId(): Promise<string | null> {
    const existing = this._cart()?.id ?? this.storedId();
    if (existing) return existing;
    try {
      const created = await this.api.create();
      this._cart.set(created);
      this.store(created.id);
      return created.id;
    } catch {
      this._error.set('We could not start a bag just now.');
      this._status.set('error');
      return null;
    }
  }

  /**
   * Runs a cart-mutating call keyed to the current cart id, recovering once
   * if that id turns out to already be a completed order rather than an
   * active cart — a stale id left over from before an order-placement path
   * cleared it (or simply a browser tab that outlived its own checkout).
   *
   * <p>Public and generic rather than folded into `add()`, because the
   * wishlist's "move to bag" needs the same resilience but calls the
   * wishlist API (which moves the item into the cart server-side), not
   * `CartApi` — so its return shape is a `Wishlist`, not a `Cart`, and this
   * store can't assume what to do with the result beyond handing it back.
   */
  async withActiveCartId<T>(operation: (cartId: string) => Promise<T>): Promise<T | null> {
    const id = await this.ensureCartId();
    if (!id) return null;
    try {
      return await operation(id);
    } catch (failure: unknown) {
      const problem = failure as { error?: { code?: string } };
      if (problem?.error?.code !== 'cart.not_active') throw failure;
      this.forget();
      const freshId = await this.ensureCartId();
      return freshId ? operation(freshId) : null;
    }
  }

  private async run(operation: () => Promise<Cart>, surfaceError = true): Promise<boolean> {
    this._status.set('loading');
    if (surfaceError) this._error.set(null);
    try {
      const cart = await operation();
      this._cart.set(cart);
      this.store(cart.id);
      this._status.set('idle');
      return true;
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      if (surfaceError) this._error.set(problem?.error?.detail ?? 'That did not work.');
      this._status.set('error');
      return false;
    }
  }

  private storedId(): string | null {
    return this.isBrowser ? safeStorage.read(CartStore.KEY) : null;
  }

  private store(id: string): void {
    if (this.isBrowser) safeStorage.write(CartStore.KEY, id);
  }

  /**
   * Drops the current cart — public so checkout can call it once an order is
   * placed. A cart that has just become an order is ORDERED server-side and
   * refuses every further write; without this, the next "add to bag" (from
   * anywhere — the product page, the wishlist's "move to bag") would keep
   * reusing that same dead id and fail the same way `restore()` already
   * recovers from when the server reports the cart gone.
   */
  forget(): void {
    this._cart.set(null);
    this._status.set('idle');
    if (this.isBrowser) safeStorage.remove(CartStore.KEY);
  }
}
