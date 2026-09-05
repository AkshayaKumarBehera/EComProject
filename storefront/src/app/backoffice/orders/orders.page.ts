import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { OrdersAdminApi, AdminOrderSummary } from './orders.api';
import { AdminPage } from '../admin-page.model';
import { PagerComponent } from '../../shared/pager/pager';

@Component({
  selector: 'app-orders-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PagerComponent],
  templateUrl: './orders.page.html',
  styleUrl: './orders.page.scss',
})
export class OrdersAdminPageComponent {

  private readonly api = inject(OrdersAdminApi);

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected readonly result = signal<AdminPage<AdminOrderSummary> | null>(null);
  protected readonly loading = signal(true);

  constructor() {
    void this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.list(this.page(), this.size));
    this.loading.set(false);
  }

  protected money(amount: number): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR',
      maximumFractionDigits: 0 }).format(amount);
  }

  protected placedOn(iso: string): string {
    return new Date(iso).toLocaleString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
  }
}
