import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MediaAdminApi, MediaAssetView, MediaType, MediaStatus } from './media.api';
import { AdminPage } from '../admin-page.model';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';

const MEDIA_TYPES: readonly MediaType[] = [
  'PRODUCT_IMAGE', 'CATEGORY_IMAGE', 'BRAND_IMAGE', 'SWATCH', 'BANNER', 'VIDEO', 'DOCUMENT',
];
const STATUSES: readonly MediaStatus[] = ['UPLOADED', 'PROCESSING', 'READY', 'FAILED', 'DELETED'];

/**
 * The Media Library — search, filter, upload, and act on any asset. Upload
 * is inline here rather than a separate screen: a dedicated "Media Upload"
 * page would just be this same file picker with nowhere else to go once it
 * finishes, so the result lands directly in the library it belongs to.
 */
@Component({
  selector: 'app-media-library-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DataGridComponent],
  templateUrl: './media-library.page.html',
  styleUrl: './media-library.page.scss',
})
export class MediaLibraryPageComponent {

  private readonly api = inject(MediaAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly mediaTypes = MEDIA_TYPES;
  protected readonly statuses = STATUSES;

  protected readonly page = signal(0);
  protected readonly size = 24;
  protected readonly result = signal<AdminPage<MediaAssetView> | null>(null);
  protected readonly loading = signal(true);
  protected readonly uploading = signal(false);

  protected query = '';
  protected mediaType: MediaType | '' = '';
  protected status: MediaStatus | '' = '';
  protected uploadMediaType: MediaType = 'PRODUCT_IMAGE';

  protected readonly columns: readonly DataGridColumn<MediaAssetView>[] = [
    { key: 'fileName', label: 'File', render: m => m.fileName ?? '(untitled)' },
    { key: 'mediaType', label: 'Type' },
    { key: 'status', label: 'Status', cellClass: m => `pill ${m.status === 'FAILED' ? 'danger' : ''}` },
    { key: 'sizeBytes', label: 'Size', render: m => this.formatSize(m.sizeBytes) },
    { key: 'createdAt', label: 'Uploaded', render: m => new Date(m.createdAt).toLocaleString('en-IN') },
  ];

  protected readonly rowKey = (asset: MediaAssetView): string => asset.id;
  protected readonly bulkActions: readonly BulkAction<MediaAssetView>[] = [
    { label: 'Delete', run: selected => this.deleteSelected(selected) },
  ];

  constructor() {
    void this.load();
  }

  protected async search(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected async clear(): Promise<void> {
    this.query = '';
    this.mediaType = '';
    this.status = '';
    await this.search();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  protected open(asset: MediaAssetView): void {
    void this.router.navigate(['/media', asset.id]);
  }

  protected async onFileSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;

    this.uploading.set(true);
    try {
      await this.api.upload(file, this.uploadMediaType);
      this.notifications.success('Uploaded. Variants generate in the background.');
      await this.load();
    } catch (failure: unknown) {
      this.notifications.error(this.describeUploadFailure(failure));
    } finally {
      this.uploading.set(false);
    }
  }

  protected async deleteSelected(selected: readonly MediaAssetView[]): Promise<void> {
    if (selected.length === 0) return;
    const confirmed = await this.confirmation.confirm({
      title: `Delete ${selected.length} asset(s)?`,
      message: 'They disappear from every product, category and brand gallery immediately.',
      confirmLabel: 'Delete',
      tone: 'danger',
    });
    if (!confirmed) return;

    await Promise.all(selected.map(asset => this.api.delete(asset.id)));
    this.notifications.success('Deleted.');
    await this.load();
  }

  protected downloadUrl(asset: MediaAssetView): string {
    return this.api.downloadUrl(asset.id);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.search({
      query: this.query.trim() || undefined,
      mediaType: this.mediaType || undefined,
      status: this.status || undefined,
    }, this.page(), this.size));
    this.loading.set(false);
  }

  private formatSize(bytes: number | null): string {
    if (bytes == null) return '—';
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  private describeUploadFailure(failure: unknown): string {
    const problem = failure as { error?: { detail?: string } };
    return problem?.error?.detail ?? 'Upload failed';
  }
}
