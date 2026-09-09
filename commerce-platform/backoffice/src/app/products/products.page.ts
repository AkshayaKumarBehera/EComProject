import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { CatalogAdminApi, AdminProductSummary } from '../catalog/catalog.api';
import { AdminPage } from '../admin-page.model';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

@Component({
  selector: 'app-products-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, FormsModule, DataGridComponent],
  templateUrl: './products.page.html',
  styleUrl: './products.page.scss',
})
export class ProductsAdminPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly router = inject(Router);

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected readonly q = signal('');
  protected readonly result = signal<AdminPage<AdminProductSummary> | null>(null);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<AdminProductSummary>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'gender', label: 'Gender', render: p => p.gender ?? '—' },
  ];

  protected readonly rowKey = (product: AdminProductSummary): string => product.id;

  constructor() {
    void this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  protected async search(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected open(product: AdminProductSummary): void {
    void this.router.navigate(['/products', product.code]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.list(this.page(), this.size, this.q() || undefined));
    this.loading.set(false);
  }
}
