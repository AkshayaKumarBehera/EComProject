import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CatalogAdminApi, AdminCategoryView } from '../catalog/catalog.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

@Component({
  selector: 'app-categories-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './categories.page.html',
  styleUrl: './categories.page.scss',
})
export class CategoriesAdminPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly router = inject(Router);

  protected readonly categories = signal<readonly AdminCategoryView[]>([]);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<AdminCategoryView>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'parents', label: 'Parents',
      render: c => c.parentCodes.length ? c.parentCodes.join(', ') : '— (department)' },
  ];

  protected readonly rowKey = (category: AdminCategoryView): string => category.id;

  constructor() {
    void this.load();
  }

  protected open(category: AdminCategoryView): void {
    void this.router.navigate(['/categories', category.code]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.categories.set(await this.api.listCategories());
    this.loading.set(false);
  }
}
