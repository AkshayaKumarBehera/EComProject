import { Component, ChangeDetectionStrategy, inject, signal, computed } from '@angular/core';
import { StoreContextService } from '../../../core/store-context';
import { formatMoney } from '../../../core/money';
import { CartStore } from '../../cart/cart.store';
import { CheckoutStore, PaymentChoice } from '../checkout.store';

interface Method {
  readonly id: PaymentChoice;
  readonly label: string;
  readonly icon: string;
}

/**
 * Step two: how it gets paid for.
 *
 * <p>The mode rail mirrors how Indian checkouts are read — UPI first, because
 * that is how most of these orders will actually be paid.
 *
 * <p>What this page deliberately does not do is take card numbers. Rendering a
 * PAN and CVV field here would put this storefront and its backend inside PCI
 * DSS scope for no benefit: the gateway's own sheet collects those fields on
 * its domain and returns a token. So each mode collects only what is genuinely
 * useful to pass along — a UPI handle, a bank preference — and the sensitive
 * part happens where it belongs.
 */
@Component({
  selector: 'app-payment-step',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './payment-step.html',
  styleUrl: './payment-step.scss',
})
export class PaymentStepComponent {

  protected readonly checkout = inject(CheckoutStore);
  protected readonly cart = inject(CartStore);
  private readonly context = inject(StoreContextService);

  protected readonly methods: readonly Method[] = [
    { id: 'UPI',        label: 'UPI',              icon: '▣' },
    { id: 'CARD',       label: 'Cards',            icon: '▭' },
    { id: 'NETBANKING', label: 'Net banking',      icon: '🏛' },
    { id: 'WALLET',     label: 'Wallet',           icon: '👛' },
    { id: 'COD',        label: 'Cash on delivery', icon: '₹' },
  ];

  protected readonly banks = ['ICICI Bank', 'State Bank of India', 'HDFC Bank',
                              'Axis Bank', 'Kotak Mahindra', 'Yes Bank'];
  protected readonly wallets = ['Amazon Pay', 'PhonePe', 'Mobikwik'];

  protected readonly active = signal<PaymentChoice>('UPI');

  /** COD is offered by the store, priced by the store, and can be withdrawn by it. */
  protected readonly cod = computed(() =>
    this.cart.paymentOptions().find(o => o.method === 'COD') ?? null);

  protected available(method: PaymentChoice): boolean {
    return method === 'COD' ? (this.cod()?.available ?? true) : true;
  }

  protected async choose(method: PaymentChoice): Promise<void> {
    if (!this.available(method)) return;
    this.active.set(method);
    await this.checkout.chooseMethod(method);
  }

  protected async pay(): Promise<void> {
    // The rail selection and the priced method can drift if the customer never
    // clicked one — commit the visible choice before charging against it.
    if (this.checkout.choice() !== this.active()) {
      await this.checkout.chooseMethod(this.active());
    }
    await this.checkout.payNow();
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected get payable(): number {
    return this.cart.cart()?.grandTotal ?? 0;
  }
}
