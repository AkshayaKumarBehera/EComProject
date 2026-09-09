import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { CustomersAdminApi, CustomerSummary } from './customers.api';
import { AdminPage } from '../admin-page.model';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

@Component({
  selector: 'app-customers-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DataGridComponent],
  templateUrl: './customers.page.html',
  styleUrl: './customers.page.scss',
})
export class CustomersAdminPageComponent {

  private readonly api = inject(CustomersAdminApi);
  private readonly router = inject(Router);

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected q = '';
  protected readonly result = signal<AdminPage<CustomerSummary> | null>(null);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<CustomerSummary>[] = [
    { key: 'email', label: 'Email' },
    { key: 'phone', label: 'Phone', render: c => c.phone ?? '—' },
    { key: 'name', label: 'Name',
      render: c => [c.firstName, c.lastName].filter(Boolean).join(' ') || '—' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'lastLoginAt', label: 'Last seen', render: c => this.since(c.lastLoginAt) },
  ];
  protected readonly rowKey = (c: CustomerSummary): string => c.id;

  constructor() {
    void this.load();
  }

  protected async search(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  protected open(customer: CustomerSummary): void {
    void this.router.navigate(['/customers', customer.id]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.list(this.page(), this.size, this.q.trim() || undefined));
    this.loading.set(false);
  }

  private since(iso: string | null): string {
    if (!iso) return 'never';
    return new Date(iso).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
  }
}
