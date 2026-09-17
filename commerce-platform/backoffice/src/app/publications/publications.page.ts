import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CatalogAdminApi, AdminPublicationRow } from '../catalog/catalog.api';
import { StoresAdminApi, StoreView } from '../stores/stores.api';
import { AdminPage } from '../admin-page.model';
import { NotificationService } from '../core/notification.service';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

/**
 * The re-scoped "Catalog Management" screen: per store, which products are
 * visible and when they went live — a view over the existing product.status
 * + product_store.visible model, not a separate Catalog/CatalogVersion
 * entity (see the architecture report's own §5.1).
 */
@Component({
  selector: 'app-publications-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './publications.page.html',
  styleUrl: './publications.page.scss',
})
export class PublicationsAdminPageComponent {

  private readonly catalog = inject(CatalogAdminApi);
  private readonly storesApi = inject(StoresAdminApi);
  private readonly notifications = inject(NotificationService);

  protected readonly stores = signal<readonly StoreView[]>([]);
  protected storeCode = '';
  protected q = '';

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected readonly result = signal<AdminPage<AdminPublicationRow> | null>(null);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<AdminPublicationRow>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'visible', label: 'Live here', cellClass: r => r.visible ? 'pill' : '',
      render: r => r.visible ? 'YES' : 'NO' },
    { key: 'publishedAt', label: 'Live since', render: r => this.since(r.publishedAt) },
  ];
  protected readonly rowKey = (row: AdminPublicationRow): string => row.productId;
  protected readonly bulkActions: readonly BulkAction<AdminPublicationRow>[] = [
    { label: 'Publish here', run: rows => this.setPublished(rows, true),
      disabled: rows => rows.every(r => r.visible) },
    { label: 'Unpublish here', run: rows => this.setPublished(rows, false),
      disabled: rows => rows.every(r => !r.visible) },
  ];

  constructor() {
    void this.init();
  }

  protected async onStoreChange(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected async search(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  private async init(): Promise<void> {
    const response = await this.storesApi.list({ size: 100, sort: 'name', direction: 'asc' });
    const stores = response.data;
    this.stores.set(stores);
    const preferred = stores.find(s => s.active) ?? stores[0];
    if (!preferred) {
      this.loading.set(false);
      return;
    }
    this.storeCode = preferred.code;
    await this.load();
  }

  private async load(): Promise<void> {
    if (!this.storeCode) return;
    this.loading.set(true);
    this.result.set(await this.catalog.publications(this.storeCode, this.page(), this.size, this.q.trim() || undefined));
    this.loading.set(false);
  }

  private async setPublished(rows: readonly AdminPublicationRow[], publish: boolean): Promise<void> {
    await Promise.all(rows.map(row => publish
      ? this.catalog.publish(row.code, this.storeCode)
      : this.catalog.unpublish(row.code, this.storeCode)));
    this.notifications.success(publish ? 'Published.' : 'Unpublished.');
    await this.load();
  }

  private since(publishedAt: string | null): string {
    if (!publishedAt) return '—';
    return new Date(publishedAt).toLocaleDateString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric' });
  }
}
