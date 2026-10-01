import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { formatMoney } from '../shared/money';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { OrdersAdminApi, AdminOrderDetail } from './orders.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

@Component({
  selector: 'app-order-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './order-detail.page.html',
  styleUrl: './order-detail.page.scss',
})
export class OrderDetailPageComponent {

  private readonly api = inject(OrdersAdminApi);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly orderNumber = inject(ActivatedRoute).snapshot.paramMap.get('orderNumber')!;

  protected readonly detail = signal<AdminOrderDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected refundAmount: number | null = null;

  constructor() {
    void this.load();
  }

  protected async refund(): Promise<void> {
    if (this.refundAmount === null || this.busy()) return;
    const amount = this.refundAmount;
    const confirmed = await this.confirmation.confirm({
      title: 'Issue a direct refund?',
      message: `This refunds ${this.money(amount)} outside the Returns flow and cannot be undone.`,
      confirmLabel: 'Issue refund',
      tone: 'danger',
    });
    if (!confirmed) return;

    this.busy.set(true);
    this.error.set(null);
    try {
      await this.api.refund(this.orderNumber, amount);
      this.refundAmount = null;
      this.notifications.success('Refund issued.');
      await this.load();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'That action failed.';
      this.error.set(message);
      this.notifications.error(message);
    } finally {
      this.busy.set(false);
    }
  }

  protected async cancel(): Promise<void> {
    if (this.busy()) return;
    const confirmed = await this.confirmation.confirm({
      title: 'Cancel this order?',
      message: 'Only possible before it has been picked. This releases any hold on stock and voids the payment authorization, and cannot be undone.',
      confirmLabel: 'Cancel order',
      tone: 'danger',
    });
    if (!confirmed) return;

    this.busy.set(true);
    this.error.set(null);
    try {
      await this.api.cancel(this.orderNumber);
      this.notifications.success('Order cancelled.');
      await this.load();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'That action failed.';
      this.error.set(message);
      this.notifications.error(message);
    } finally {
      this.busy.set(false);
    }
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.detail.set(await this.api.one(this.orderNumber));
    this.loading.set(false);
  }

  /**
   * Every figure on this page belongs to one order, so the currency comes from
   * the order rather than from each call site. A payment carries its own, which
   * is normally the same and is used where it is available.
   */
  protected money(amount: number, currency?: string): string {
    return formatMoney(amount, currency ?? this.detail()?.order.currency);
  }

  protected dateTime(iso: string | null): string {
    if (!iso) return '—';
    return new Date(iso).toLocaleString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
  }
}
