import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { StoresAdminApi, StoreView } from './stores.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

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

  constructor() {
    void this.load();
  }

  protected open(store: StoreView): void {
    void this.router.navigate(['/stores', store.code]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.stores.set(await this.api.list());
    this.loading.set(false);
  }
}
