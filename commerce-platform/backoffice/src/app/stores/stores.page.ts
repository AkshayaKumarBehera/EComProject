import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { StoresAdminApi, StoreView } from './stores.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { NotificationService } from '../core/notification.service';
import { toCsv, downloadText } from '../shared/csv';

@Component({
  selector: 'app-stores-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './stores.page.html',
  styleUrl: './stores.page.scss',
})
export class StoresAdminPageComponent {

  private readonly api = inject(StoresAdminApi);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);

  protected readonly stores = signal<readonly StoreView[]>([]);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<StoreView>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'currency', label: 'Currency/Locale',
      render: s => `${s.defaultCurrency} · ${s.defaultLocale}` },
    { key: 'country', label: 'Country' },
    { key: 'active', label: 'Status', cellClass: () => 'pill',
      render: s => s.active ? 'ACTIVE' : 'INACTIVE' },
  ];

  protected readonly rowKey = (store: StoreView): string => store.id;

  protected readonly bulkActions: readonly BulkAction<StoreView>[] = [
    { label: 'Activate', run: rows => this.setActive(rows, true),
      disabled: rows => rows.every(s => s.active) },
    { label: 'Deactivate', run: rows => this.setActive(rows, false),
      disabled: rows => rows.every(s => !s.active) },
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
      country: s.country, active: s.active,
    }));
    downloadText('stores.csv', toCsv(
      ['code', 'name', 'defaultCurrency', 'defaultLocale', 'country', 'active'], rows));
  }

  private async setActive(rows: readonly StoreView[], active: boolean): Promise<void> {
    await Promise.all(rows.map(store => active ? this.api.activate(store.code) : this.api.deactivate(store.code)));
    this.notifications.success(active ? 'Stores activated.' : 'Stores deactivated.');
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.stores.set(await this.api.list());
    this.loading.set(false);
  }
}
