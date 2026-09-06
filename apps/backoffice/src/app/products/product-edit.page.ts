import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CatalogAdminApi, ProductDetails, Axis, Variant, GalleryItem } from '../catalog/catalog.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';

/** Create when the route has no `code`, edit when it does — one form either way. */
@Component({
  selector: 'app-product-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent, DataGridComponent],
  templateUrl: './product-edit.page.html',
  styleUrl: './product-edit.page.scss',
})
export class ProductEditPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly status = signal<string | null>(null);

  protected newCode = '';
  protected name = '';
  protected summary = '';
  protected description = '';
  protected gender = '';
  protected ageGroup = '';
  protected returnable = true;

  // ---- variants ----
  protected readonly axes = signal<readonly Axis[]>([]);
  protected readonly variants = signal<readonly Variant[]>([]);
  protected readonly variantsLoading = signal(true);

  protected readonly variantColumns: readonly DataGridColumn<Variant>[] = [
    { key: 'sku', label: 'SKU' },
    { key: 'axes', label: 'Axes',
      render: v => Object.entries(v.axes).map(([axis, value]) => `${axis}: ${value}`).join(', ') || '—' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
  ];
  protected readonly variantRowKey = (v: Variant): string => v.id;
  protected readonly variantBulkActions: readonly BulkAction<Variant>[] = [
    { label: 'Discontinue', run: selected => this.discontinueSelected(selected),
      disabled: selected => selected.every(v => v.status === 'DISCONTINUED') },
  ];

  protected newSku = '';
  protected newEan = '';
  protected newAxisValues: Record<string, string> = {};

  protected newAxisCode = '';
  protected newAxisName = '';
  protected targetAxisForNewValue = '';
  protected newAxisValueCode = '';
  protected newAxisValueName = '';

  // ---- media ----
  protected readonly gallery = signal<readonly GalleryItem[]>([]);
  protected readonly galleryLoading = signal(true);
  protected readonly uploading = signal(false);

  constructor() {
    if (this.code) {
      void this.load(this.code).then(() => this.loadCatalogExtras());
    }
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    const details: ProductDetails = {
      name: this.name.trim(),
      summary: this.summary.trim() || null,
      description: this.description.trim() || null,
      gender: this.gender || null,
      ageGroup: this.ageGroup || null,
      returnable: this.returnable,
    };
    try {
      if (this.isNew) {
        const created = await this.api.createProduct(this.newCode.trim(), details);
        this.notifications.success('Product created.');
        void this.router.navigate(['/products', created.code]);
      } else {
        await this.api.updateProduct(this.code!, details);
        this.notifications.success('Product saved.');
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async activate(): Promise<void> {
    await this.transition(() => this.api.activateProduct(this.code!), 'Product activated.');
  }

  protected async archive(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Archive this product?',
      message: 'It stops being sellable everywhere it is currently published.',
      confirmLabel: 'Archive',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.archiveProduct(this.code!), 'Product archived.');
  }

  // ---- variants ----

  protected async createVariant(): Promise<void> {
    if (!this.code || this.busy() || !this.newSku.trim()) return;
    this.busy.set(true);
    try {
      const axisValues: Record<string, string> = {};
      for (const axis of this.axes()) {
        const value = this.newAxisValues[axis.code];
        if (value) axisValues[axis.code] = value;
      }
      await this.api.createVariant(this.code, this.newSku.trim(), this.newEan.trim() || null, axisValues);
      this.newSku = '';
      this.newEan = '';
      this.newAxisValues = {};
      this.notifications.success('Variant created.');
      this.variants.set(await this.api.listVariants(this.code));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async discontinueSelected(selected: readonly Variant[]): Promise<void> {
    if (!this.code || selected.length === 0) return;
    const confirmed = await this.confirmation.confirm({
      title: 'Discontinue the selected SKUs?',
      message: `${selected.length} variant(s) will stop being sellable. This cannot be undone.`,
      confirmLabel: 'Discontinue',
      tone: 'danger',
    });
    if (!confirmed) return;
    try {
      await Promise.all(selected.map(v => this.api.discontinueVariant(v.id)));
      this.notifications.success('Variant(s) discontinued.');
      this.variants.set(await this.api.listVariants(this.code));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    }
  }

  protected async createAxis(): Promise<void> {
    if (!this.newAxisCode.trim() || !this.newAxisName.trim()) return;
    try {
      await this.api.createVariantAxis(this.newAxisCode.trim(), this.newAxisName.trim());
      this.newAxisCode = '';
      this.newAxisName = '';
      this.notifications.success('Axis created.');
      this.axes.set(await this.api.listVariantAxes());
    } catch (failure: unknown) {
      this.reportFailure(failure);
    }
  }

  protected async addAxisValue(): Promise<void> {
    if (!this.targetAxisForNewValue || !this.newAxisValueCode.trim() || !this.newAxisValueName.trim()) return;
    try {
      await this.api.addAxisValue(this.targetAxisForNewValue, this.newAxisValueCode.trim(),
        this.newAxisValueName.trim());
      this.newAxisValueCode = '';
      this.newAxisValueName = '';
      this.notifications.success('Value added.');
      this.axes.set(await this.api.listVariantAxes());
    } catch (failure: unknown) {
      this.reportFailure(failure);
    }
  }

  // ---- media ----

  protected async onFileSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file || !this.code) return;
    this.uploading.set(true);
    try {
      const uploaded = await this.api.uploadMedia(file);
      await this.api.attachMedia(this.code, uploaded.mediaId, 'GALLERY', this.gallery().length);
      this.notifications.success('Image uploaded.');
      this.gallery.set(await this.api.productGallery(this.code));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.uploading.set(false);
      input.value = '';
    }
  }

  protected async removeMedia(mediaId: string): Promise<void> {
    if (!this.code) return;
    const confirmed = await this.confirmation.confirm({
      title: 'Remove this image?',
      message: 'It disappears from the gallery immediately.',
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    try {
      await this.api.detachMedia(this.code, mediaId);
      this.notifications.success('Image removed.');
      this.gallery.set(await this.api.productGallery(this.code));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    }
  }

  private async load(code: string): Promise<void> {
    const detail = await this.api.productDetails(code);
    this.name = detail.name;
    this.summary = detail.summary ?? '';
    this.description = detail.description ?? '';
    this.gender = detail.gender ?? '';
    this.ageGroup = detail.ageGroup ?? '';
    this.returnable = detail.returnable;
    this.status.set(detail.status);
    this.loading.set(false);
  }

  private async loadCatalogExtras(): Promise<void> {
    if (!this.code) return;
    this.variantsLoading.set(true);
    this.galleryLoading.set(true);
    const [axes, variants, gallery] = await Promise.all([
      this.api.listVariantAxes(), this.api.listVariants(this.code), this.api.productGallery(this.code),
    ]);
    this.axes.set(axes);
    this.variants.set(variants);
    this.gallery.set(gallery);
    this.variantsLoading.set(false);
    this.galleryLoading.set(false);
  }

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.status.set(await this.api.productDetails(this.code!).then(d => d.status));
      this.notifications.success(successMessage);
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private reportFailure(failure: unknown): void {
    const problem = failure as { error?: { detail?: string } };
    const message = problem?.error?.detail ?? 'That action failed.';
    this.error.set(message);
    this.notifications.error(message);
  }
}
