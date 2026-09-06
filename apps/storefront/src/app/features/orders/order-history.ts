import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { OrdersApi, OrderSummary } from './orders.api';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';

/**
 * Recent orders.
 *
 * <p>Status is shown as a plain phrase rather than the enum: `IN_FULFILMENT`
 * means nothing to a customer, and a storefront that leaks internal state names
 * is a storefront nobody proofread.
 */
@Component({
  selector: 'app-order-history',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './order-history.html',
  styleUrl: './order-history.scss',
})
export class OrderHistoryComponent {

  private readonly api = inject(OrdersApi);
  private readonly context = inject(StoreContextService);

  protected readonly orders = signal<readonly OrderSummary[]>([]);

  async load(): Promise<void> {
    try {
      this.orders.set(await this.api.history());
    } catch {
      this.orders.set([]);
    }
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected link(order: OrderSummary): string {
    return `/${this.context.market().urlPrefix}/orders/${order.orderNumber}`;
  }

  protected placedOn(order: OrderSummary): string {
    return new Intl.DateTimeFormat(this.context.locale(),
      { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(order.placedAt));
  }

  protected isComplete(order: OrderSummary): boolean {
    return order.status === 'DELIVERED' || order.status === 'COMPLETED';
  }

  /** Internal state names are never shown to a customer. */
  protected statusOf(order: OrderSummary): string {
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
    return labels[order.status] ?? 'Processing';
  }
}
