import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CartsAdminApi, AbandonedCartRow } from './carts.api';
import { AdminPage } from '../admin-page.model';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

/** Read-only cart-recovery visibility — see `CartsAdminApi.abandoned`'s own note on scope. */
@Component({
  selector: 'app-carts-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DataGridComponent],
  templateUrl: './carts.page.html',
  styleUrl: './carts.page.scss',
})
export class CartsAdminPageComponent {

  private readonly api = inject(CartsAdminApi);

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected hours = 24;
  protected readonly result = signal<AdminPage<AbandonedCartRow> | null>(null);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<AbandonedCartRow>[] = [
    { key: 'who', label: 'Who', render: c => c.guestEmail ?? c.customerId ?? 'Unknown' },
    { key: 'itemCount', label: 'Items', align: 'end' },
    { key: 'grandTotal', label: 'Value', align: 'end', render: c => this.money(c.grandTotal) },
    { key: 'updatedAt', label: 'Last touched', render: c => this.since(c.updatedAt) },
  ];
  protected readonly rowKey = (c: AbandonedCartRow): string => c.id;

  constructor() {
    void this.load();
  }

  protected async onHoursChange(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.abandoned(this.hours, this.page(), this.size));
    this.loading.set(false);
  }

  private money(amount: number): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR',
      maximumFractionDigits: 0 }).format(amount);
  }

  private since(iso: string): string {
    return new Date(iso).toLocaleString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
  }
}
