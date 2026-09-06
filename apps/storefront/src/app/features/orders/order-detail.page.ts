import { Component, ChangeDetectionStrategy, inject, input, signal, effect } from '@angular/core';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import { OrdersApi, OrderDetail } from './orders.api';

/**
 * One order, in full — what was bought, what it cost, where it's going.
 *
 * <p>Client-rendered like the rest of the account area: it's per-customer and
 * behind a token, so there's nothing to prerender and nothing a crawler
 * should see.
 */
@Component({
  selector: 'app-order-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent],
  templateUrl: './order-detail.page.html',
  styleUrl: './order-detail.page.scss',
})
export class OrderDetailPageComponent {

  /** Bound from the :orderNumber route param via withComponentInputBinding. */
  readonly orderNumber = input.required<string>();

  private readonly api = inject(OrdersApi);
  private readonly context = inject(StoreContextService);

  protected readonly order = signal<OrderDetail | null>(null);
  protected readonly notFound = signal(false);

  constructor() {
    // Not called directly: `orderNumber` is a required input bound from the
    // route, and isn't set yet when the constructor runs. An effect defers
    // the read until Angular has actually assigned it.
    effect(() => { void this.load(this.orderNumber()); });
  }

  private async load(orderNumber: string): Promise<void> {
    try {
      this.order.set(await this.api.byNumber(orderNumber));
    } catch {
      this.notFound.set(true);
    }
  }

  protected link(path: string): string {
    return `/${this.context.market().urlPrefix}/${path}`;
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected placedOn(order: OrderDetail): string {
    return new Intl.DateTimeFormat(this.context.locale(),
      { day: 'numeric', month: 'long', year: 'numeric' }).format(new Date(order.placedAt));
  }

  protected shippingLines(order: OrderDetail): string {
    const a = order.shipping;
    return [a.line1, a.line2, `${a.city}, ${a.state} ${a.postalCode}`]
      .filter(Boolean).join(', ');
  }

  /** Internal state names are never shown to a customer. */
  protected statusLabel(status: string): string {
    const labels: Record<string, string> = {
      PLACED: 'Placed',
      AWAITING_PAYMENT: 'Awaiting payment',
      PAYMENT_FAILED: 'Payment failed',
      CONFIRMED: 'Confirmed',
      IN_FULFILMENT: 'Being packed',
      PARTIALLY_SHIPPED: 'Partly shipped',
      SHIPPED: 'On its way',
      DELIVERED: 'Delivered',
      COMPLETED: 'Completed',
      CANCELLED: 'Cancelled',
    };
    return labels[status] ?? 'Processing';
  }

  protected paymentLabel(method: string): string {
    return method === 'COD' ? 'Cash on delivery' : 'Prepaid';
  }
}
