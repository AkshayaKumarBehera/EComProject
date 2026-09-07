import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CustomersAdminApi, CustomerDetail } from './customers.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

@Component({
  selector: 'app-customer-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './customer-detail.page.html',
  styleUrl: './customer-detail.page.scss',
})
export class CustomerDetailPageComponent {

  private readonly api = inject(CustomersAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly customerId = inject(ActivatedRoute).snapshot.paramMap.get('id')!;

  protected readonly detail = signal<CustomerDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    void this.load();
  }

  protected async disable(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Suspend this account?',
      message: 'They will no longer be able to sign in. This can be reversed.',
      confirmLabel: 'Suspend',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.run(() => this.api.disable(this.customerId), 'Account suspended.');
  }

  protected async enable(): Promise<void> {
    await this.run(() => this.api.enable(this.customerId), 'Account reinstated.');
  }

  protected async close(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Close this account permanently?',
      message: 'This removes the customer’s personal data and cannot be undone. Their order history stays for tax records.',
      confirmLabel: 'Close account',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.run(() => this.api.close(this.customerId), 'Account closed.');
  }

  private async run(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.notifications.success(successMessage);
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
    this.detail.set(await this.api.one(this.customerId));
    this.loading.set(false);
  }

  protected openOrder(orderNumber: string): void {
    void this.router.navigate(['/orders', orderNumber]);
  }

  protected money(amount: number): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR',
      maximumFractionDigits: 0 }).format(amount);
  }

  protected dateTime(iso: string | null): string {
    if (!iso) return '—';
    return new Date(iso).toLocaleString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
  }
}
