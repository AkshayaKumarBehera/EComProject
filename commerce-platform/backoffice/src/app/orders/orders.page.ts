import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { OrdersAdminApi, AdminOrderSummary } from './orders.api';
import { AdminPage } from '../admin-page.model';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

@Component({
  selector: 'app-orders-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DataGridComponent],
  templateUrl: './orders.page.html',
  styleUrl: './orders.page.scss',
})
export class OrdersAdminPageComponent {

  private readonly api = inject(OrdersAdminApi);
  private readonly router = inject(Router);

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected readonly result = signal<AdminPage<AdminOrderSummary> | null>(null);
  protected readonly loading = signal(true);

  // No column is sortable yet — /admin/v1/orders takes no sort param, and a
  // client-side sort of one server page would just misrepresent the data.
  protected readonly columns: readonly DataGridColumn<AdminOrderSummary>[] = [
    { key: 'orderNumber', label: 'Order #' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'customer', label: 'Placed by',
      render: order => order.guestEmail ?? order.customerId ?? '—' },
    { key: 'grandTotal', label: 'Total', align: 'end', render: order => this.money(order.grandTotal) },
    { key: 'placedAt', label: 'Placed at', render: order => this.placedOn(order.placedAt) },
  ];

  protected readonly rowKey = (order: AdminOrderSummary): string => order.id;

  constructor() {
    void this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  protected open(order: AdminOrderSummary): void {
    void this.router.navigate(['/orders', order.orderNumber]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.list(this.page(), this.size));
    this.loading.set(false);
  }

  private money(amount: number): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR',
      maximumFractionDigits: 0 }).format(amount);
  }

  private placedOn(iso: string): string {
    return new Date(iso).toLocaleString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
  }
}
