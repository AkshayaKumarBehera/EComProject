import { Injectable, inject, signal, computed, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../../core/safe-storage';
import { CartStore } from '../cart/cart.store';
import { CheckoutApi } from './checkout.api';
import { ExpressAddress, ExpressOffer, PaymentView, PlacedOrder, ShippingAddress } from './checkout.models';

export type CheckoutStep = 'address' | 'payment' | 'placed';

/** What the customer picked in the payment rail, before it maps onto a gateway. */
export type PaymentChoice = 'UPI' | 'CARD' | 'NETBANKING' | 'WALLET' | 'COD';

interface PendingOrder { orderNumber: string; guestToken: string | null; }

/**
 * Checkout, as three steps over one cart.
 *
 * <p>The order is placed when the customer commits to paying, not when they
 * finish typing an address. That ordering is forced by the money: cash on
 * delivery carries a surcharge, so choosing it changes the amount owed. An
 * order placed before the payment method is known has already been priced,
 * invoiced and stock-reserved at a total that the customer's next click can
 * invalidate — and the invoice is the part that cannot simply be re-summed.
 *
 * <p>Once placed, the order number survives in storage. A customer who abandons
 * the provider's payment sheet and comes back must resume the order they
 * already have; placing a second would reserve stock twice and issue two GST
 * invoices for one purchase.
 */
@Injectable({ providedIn: 'root' })
export class CheckoutStore {

  private static readonly PENDING_KEY = 'kala.checkout.pending';
  private static readonly ADDRESS_KEY = 'kala.checkout.address';

  private readonly api = inject(CheckoutApi);
  private readonly cart = inject(CartStore);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  private readonly _step = signal<CheckoutStep>('address');
  private readonly _address = signal<ShippingAddress | null>(null);
  private readonly _choice = signal<PaymentChoice | null>(null);
  private readonly _order = signal<PlacedOrder | null>(null);
  private readonly _payment = signal<PaymentView | null>(null);
  private readonly _busy = signal(false);
  private readonly _error = signal<string | null>(null);
  private readonly _notice = signal<string | null>(null);
  private readonly _express = signal<ExpressOffer | null>(null);
  private readonly _expressActive = signal(false);

  readonly step = this._step.asReadonly();
  readonly address = this._address.asReadonly();
  readonly choice = this._choice.asReadonly();
  readonly order = this._order.asReadonly();
  readonly payment = this._payment.asReadonly();
  readonly busy = this._busy.asReadonly();
  readonly error = this._error.asReadonly();
  /** A total that moved under the customer, surfaced rather than applied quietly. */
  readonly notice = this._notice.asReadonly();

  readonly isCod = computed(() => this._choice() === 'COD');

  // --------------------------------------------------------------- express

  /** What express checkout would do for this shopper; null until asked, or if it cannot be. */
  readonly express = this._express.asReadonly();
  /** Whether this checkout is using the customer's default addresses. */
  readonly expressActive = this._expressActive.asReadonly();
  /** The default billing address, while express checkout is in use. */
  readonly billing = computed(() =>
    this._expressActive() ? this._express()?.billing ?? null : null);

  /**
   * Asks the server whether express checkout is available. The server decides —
   * the store's switch, whether the shopper is signed in, whether both default
   * addresses exist — and a failure to ask simply means it is not offered.
   */
  async loadExpress(): Promise<void> {
    try {
      this._express.set(await this.api.expressOffer());
    } catch {
      this._express.set(null);
    }
  }

  /**
   * Skips the address step, using the defaults the server named.
   *
   * @return whether it was applied; false if it is not available right now
   */
  useExpress(): boolean {
    const offer = this._express();
    if (!offer?.available || !offer.shipping) return false;
    this._expressActive.set(true);
    // Shown as "Delivering to…", never sent: placement ignores the browser's
    // address in express mode, and nothing here is remembered across reloads.
    this._address.set(toShippingAddress(offer.shipping));
    this._error.set(null);
    this._step.set('payment');
    return true;
  }

  // ------------------------------------------------------------- step one

  /**
   * Accepts the delivery address and moves on. Nothing is placed here — this
   * step only decides where the parcel goes, and the customer can still change
   * their mind about the amount.
   */
  useAddress(address: ShippingAddress): void {
    this._address.set(address);
    this._error.set(null);
    this.remember(CheckoutStore.ADDRESS_KEY, address);
    this._step.set('payment');
  }

  backToAddress(): void {
    this._error.set(null);
    this._expressActive.set(false);
    this._step.set('address');
  }

  // ------------------------------------------------------------- step two

  /**
   * Records the payment choice and re-prices the cart through it.
   *
   * <p>Only the prepaid/COD distinction reaches the server, because that is the
   * only one that changes what is owed — a UPI cart and a card cart cost the
   * same. The surcharge is applied by the backend and read back, never added
   * here.
   */
  async chooseMethod(choice: PaymentChoice): Promise<void> {
    this._choice.set(choice);
    this._error.set(null);

    const before = this.cart.cart()?.grandTotal ?? null;
    const applied = await this.cart.choosePayment(choice === 'COD' ? 'COD' : 'PREPAID');
    if (!applied) {
      this._error.set('We could not apply that payment method. Please try another.');
      return;
    }

    const after = this.cart.cart()?.grandTotal ?? null;
    this._notice.set(before !== null && after !== null && before !== after
      ? 'The amount payable has changed for this payment method. Please check the order summary before you pay.'
      : null);
  }

  dismissNotice(): void { this._notice.set(null); }

  /**
   * Places the order, then starts payment against it.
   *
   * <p>Two calls, in this order, and the gap between them is deliberate: if
   * placement succeeds and payment does not, an unpaid order exists and can be
   * resumed. The reverse — money taken against nothing — has no such recovery.
   */
  async payNow(): Promise<boolean> {
    const cartId = this.cart.cart()?.id;
    const address = this._address();
    const choice = this._choice();
    if (!cartId || !address || !choice) return false;

    this._busy.set(true);
    this._error.set(null);
    try {
      const order = this._order() ?? (this._expressActive()
        ? await this.api.placeExpress(cartId)
        : await this.api.placeOrder({ cartId, ...address }));
      this._order.set(order);
      this.remember(CheckoutStore.PENDING_KEY,
        { orderNumber: order.orderNumber, guestToken: order.guestLookupToken });

      const payment = await this.api.startPayment(order.orderNumber, choice,
        order.guestLookupToken);
      this._payment.set(payment);
      this._step.set('placed');
      this.clearPending();
      this.forget(CheckoutStore.ADDRESS_KEY);
      // The cart is now an order and refuses every further write; holding on
      // to its id would make the next "add to bag" — from anywhere — fail
      // against a cart that can never be modified again.
      this.cart.forget();
      return true;
    } catch (failure: unknown) {
      this._error.set(this.explain(failure));
      // Express stopped being possible between the offer and the order (a
      // default address changed, the country moved): fall back to the ordinary
      // address step, which can always proceed, rather than strand the customer.
      if (this._expressActive() && this.isExpressRefusal(failure)) {
        this._expressActive.set(false);
        this._express.set(null);
        this._step.set('address');
      }
      return false;
    } finally {
      this._busy.set(false);
    }
  }

  private isExpressRefusal(failure: unknown): boolean {
    const code = (failure as { error?: { code?: string } })?.error?.code ?? '';
    return code.startsWith('express.');
  }

  // -------------------------------------------------------------- resuming

  /**
   * Picks up an order that was placed but never paid for.
   *
   * <p>Returning to a checkout with stock already reserved and an invoice
   * number already issued must not start again from the bag.
   */
  async resume(): Promise<void> {
    const pending = this.recall<PendingOrder>(CheckoutStore.PENDING_KEY);
    if (!pending) {
      const address = this.recall<ShippingAddress>(CheckoutStore.ADDRESS_KEY);
      if (address) this._address.set(address);
      return;
    }
    try {
      const order = await this.api.order(pending.orderNumber, pending.guestToken);
      const payment = await this.api.payment(pending.orderNumber, pending.guestToken)
        .catch(() => null);

      this._order.set(order);
      this._payment.set(payment);

      if (payment && (payment.status === 'AUTHORIZED' || payment.status === 'CAPTURED')) {
        this._step.set('placed');
        this.clearPending();
      } else {
        // Placed and unpaid: the address is settled, the money is not.
        this._step.set('payment');
      }
    } catch {
      // The order is gone, or this browser has no claim to it. Starting over is
      // the only honest outcome, and is better than a checkout stuck on an
      // order the customer cannot see.
      this.clearPending();
    }
  }

  clearPending(): void { this.forget(CheckoutStore.PENDING_KEY); }

  reset(): void {
    this._expressActive.set(false);
    this._step.set('address');
    this._order.set(null);
    this._payment.set(null);
    this._choice.set(null);
    this._error.set(null);
    this._notice.set(null);
    this.clearPending();
    this.forget(CheckoutStore.ADDRESS_KEY);
  }

  // ---------------------------------------------------------------- detail

  /**
   * Turns a server error code into something the customer can act on.
   *
   * <p>The server's messages are written for whoever reads the logs. "Stale
   * cart" is accurate and tells a shopper nothing about what to do next.
   */
  private explain(failure: unknown): string {
    const problem = failure as { error?: { code?: string; detail?: string } };
    switch (problem?.error?.code) {
      case 'order.out_of_stock':
        return 'Something in your bag sold out while you were checking out. '
             + 'Please review your bag and try again.';
      case 'order.stale_cart':
        return 'Your bag changed while you were checking out. Please review it and try again.';
      case 'order.empty_cart':
        return 'Your bag is empty.';
      case 'order.origin_not_registered':
      case 'payment.no_merchant_account':
        return 'We cannot take payment for this order right now. Nothing has been charged — '
             + 'please contact us and we will complete it for you.';
      case 'cart.payment_method':
        return 'That payment method is not available for this order.';
      case 'express.unavailable':
        return 'Express checkout is not available for your account right now. '
             + 'Please enter your delivery address below.';
      case 'express.sign_in_required':
        return 'Please sign in to use express checkout.';
      default:
        return problem?.error?.detail ?? 'We could not complete that. Please try again.';
    }
  }

  private remember(key: string, value: unknown): void {
    if (this.isBrowser) safeStorage.write(key, JSON.stringify(value));
  }

  private recall<T>(key: string): T | null {
    if (!this.isBrowser) return null;
    const raw = safeStorage.read(key);
    if (!raw) return null;
    try { return JSON.parse(raw) as T; } catch { return null; }
  }

  private forget(key: string): void {
    if (this.isBrowser) safeStorage.remove(key);
  }
}

/** An express address in the shape the address display uses. Display only: never sent. */
function toShippingAddress(a: ExpressAddress): ShippingAddress {
  return {
    recipientName: a.recipientName, phone: a.phone, line1: a.line1, line2: a.line2,
    city: a.city, postalCode: a.postalCode, shipStateCode: null, guestEmail: null,
    shipCountry: a.country, shipRegion: a.state,
  };
}
