import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { WarehousesAdminApi, WarehouseView } from './warehouses.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

@Component({
  selector: 'app-warehouses-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './warehouses.page.html',
  styleUrl: './warehouses.page.scss',
})
export class WarehousesAdminPageComponent {

  private readonly api = inject(WarehousesAdminApi);
  private readonly router = inject(Router);

  protected readonly warehouses = signal<readonly WarehouseView[]>([]);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<WarehouseView>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'warehouseType', label: 'Type' },
    { key: 'city', label: 'City', render: w => w.city ?? '—' },
    { key: 'active', label: 'Status', cellClass: () => 'pill',
      render: w => w.active ? 'ACTIVE' : 'INACTIVE' },
  ];

  protected readonly rowKey = (warehouse: WarehouseView): string => warehouse.id;

  constructor() {
    void this.load();
  }

  protected open(warehouse: WarehouseView): void {
    void this.router.navigate(['/warehouses', warehouse.code]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.warehouses.set(await this.api.list());
    this.loading.set(false);
  }
}
