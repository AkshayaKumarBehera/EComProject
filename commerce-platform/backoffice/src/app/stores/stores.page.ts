import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { StoresAdminApi, StoreView } from './stores.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, DataGridSort, BulkAction } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { NotificationService } from '../core/notification.service';
import { ConfirmationService } from '../core/confirmation.service';
import { toCsv, downloadText } from '../shared/csv';

@Component({
  selector: 'app-stores-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './stores.page.html',
  styleUrl: './stores.page.scss',
})
export class StoresAdminPageComponent {

  private readonly api = inject(StoresAdminApi);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly confirmation = inject(ConfirmationService);

  protected readonly stores = signal<readonly StoreView[]>([]);
  protected readonly loading = signal(true);
  protected readonly totalCount = signal(0);
  protected readonly page = signal(0);
  protected readonly sort = signal<DataGridSort>({ key: 'updatedAt', dir: 'desc' });
  protected readonly size = 25;
  protected query = '';
  protected status = '';
  protected country = '';

  protected readonly columns: readonly DataGridColumn<StoreView>[] = [
    { key: 'name', label: 'Store name', sortable: true },
    { key: 'code', label: 'Store code', sortable: true },
    { key: 'websiteCount', label: 'Websites', align: 'end' },
    { key: 'currency', label: 'Currency/Locale',
      render: s => `${s.defaultCurrency} · ${s.defaultLocale}` },
    { key: 'country', label: 'Country', sortable: true },
    { key: 'status', label: 'Status', sortable: true, cellClass: () => 'pill' },
    { key: 'updatedAt', label: 'Updated', sortable: true,
      render: s => new Date(s.updatedAt).toLocaleDateString('en-IN') },
  ];

  protected readonly rowKey = (store: StoreView): string => store.id;

  protected readonly bulkActions: readonly BulkAction<StoreView>[] = [
    { label: 'Activate', run: rows => this.setActive(rows, true),
      disabled: rows => rows.some(s => s.status === 'ARCHIVED') || rows.every(s => s.active) },
    { label: 'Deactivate', run: rows => this.setActive(rows, false),
      disabled: rows => rows.every(s => !s.active) },
    { label: 'Archive', run: rows => this.archive(rows),
      disabled: rows => rows.every(s => s.status === 'ARCHIVED') },
  ];

  constructor() {
    void this.load();
  }

  protected open(store: StoreView): void {
    void this.router.navigate(['/stores', store.code]);
  }

  protected exportCsv(): void {
    const rows = this.stores().map(s => ({
      code: s.code, name: s.name, defaultCurrency: s.defaultCurrency, defaultLocale: s.defaultLocale,
      country: s.country, status: s.status, websites: s.websiteCount, updatedAt: s.updatedAt,
    }));
    downloadText('stores.csv', toCsv(
      ['code', 'name', 'defaultCurrency', 'defaultLocale', 'country', 'status', 'websites', 'updatedAt'], rows));
  }

  protected search(): void { this.page.set(0); void this.load(); }
  protected refresh(): void { void this.load(); }
  protected changePage(page: number): void { this.page.set(page); void this.load(); }
  protected changeSort(sort: DataGridSort): void { this.sort.set(sort); this.page.set(0); void this.load(); }

  private async setActive(rows: readonly StoreView[], active: boolean): Promise<void> {
    const eligible = active ? rows : rows.filter(store => store.active);
    await Promise.all(eligible.map(store => active ? this.api.activate(store.code) : this.api.deactivate(store.code)));
    this.notifications.success(active ? 'Stores activated.' : 'Stores deactivated.');
    await this.load();
  }

  private async archive(rows: readonly StoreView[]): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: `Archive ${rows.length} store${rows.length === 1 ? '' : 's'}?`,
      message: 'Archived stores remain visible for audit and cannot be reopened.',
      confirmLabel: 'Archive',
      tone: 'danger',
    });
    if (!confirmed) return;
    await Promise.all(rows.filter(store => store.status !== 'ARCHIVED')
      .map(store => this.api.changeStatus(store.code, 'ARCHIVED')));
    this.notifications.success('Stores archived.');
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    try {
      const sorting = this.sort();
      const result = await this.api.list({ q: this.query.trim(), status: this.status,
        country: this.country.trim().toUpperCase(), page: this.page(), size: this.size,
        sort: sorting.key, direction: sorting.dir });
      this.stores.set(result.data);
      this.totalCount.set(result.page.totalElements);
    } finally {
      this.loading.set(false);
    }
  }
}
