import { Component, ChangeDetectionStrategy, inject, afterNextRender } from '@angular/core';
import { CheckoutHeaderComponent, CheckoutStage } from '../../shared/checkout-header/checkout-header';
import { TrustFooterComponent } from '../../shared/trust-footer/trust-footer';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import { CartStore } from '../cart/cart.store';
import { AuthStore } from '../user/auth.store';
import { CheckoutStore } from './checkout.store';
import { ShippingAddress, PlacedOrder } from './checkout.models';
import { AddressStepComponent } from './address-step/address-step';
import { PaymentStepComponent } from './payment-step/payment-step';
import { OrderSummaryComponent } from './order-summary/order-summary';

/**
 * Checkout.
 *
 * <p>A shell over two steps and a confirmation. It owns no money logic of its
 * own — the steps read the server's cart, and the store owns the ordering of
 * placement and payment.
 *
 * <p>Client-rendered: it needs the cart, possibly a session, and has nothing a
 * crawler should ever see.
 */
@Component({
  selector: 'app-checkout-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CheckoutHeaderComponent, TrustFooterComponent, AddressStepComponent,
            PaymentStepComponent, OrderSummaryComponent],
  templateUrl: './checkout.page.html',
  styleUrl: './checkout.page.scss',
})
export class CheckoutPageComponent {

  protected readonly store = inject(CheckoutStore);
  protected readonly cart = inject(CartStore);
  protected readonly auth = inject(AuthStore);
  private readonly context = inject(StoreContextService);

  constructor() {
    afterNextRender(async () => {
      await this.cart.restore();
      await this.cart.loadOptions();
      // An order already placed but unpaid outranks starting over.
      await this.store.resume();
      await this.store.loadExpress();
      // Arrived from "Express checkout" in the bag: apply it once the server has
      // confirmed it is still available, unless there is an order to resume.
      if (this.store.step() === 'address' && this.wantsExpress()) this.store.useExpress();
    });
  }

  protected readonly stage = (): CheckoutStage =>
    this.store.step() === 'address' ? 'address' : 'payment';

  /** The bag's "Express checkout" button links here with `?express=1`: a full page load, so a flag in the URL is what survives it. */
  private wantsExpress(): boolean {
    return new URLSearchParams(location.search).get('express') === '1';
  }

  protected onAddress(address: ShippingAddress): void {
    this.store.useAddress(address);
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected path(page: string): string {
    return this.context.path(page);
  }

  protected trackingLink(order: PlacedOrder): string {
    return `${location.origin}${this.path('orders/' + order.orderNumber)}`
         + `?token=${order.guestLookupToken}`;
  }

  protected paidFor(status: string): boolean {
    return status === 'AUTHORIZED' || status === 'CAPTURED';
  }
}
