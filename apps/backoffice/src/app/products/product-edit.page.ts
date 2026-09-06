import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CatalogAdminApi, ProductDetails } from '../catalog/catalog.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

/** Create when the route has no `code`, edit when it does — one form either way. */
@Component({
  selector: 'app-product-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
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

  constructor() {
    if (this.code) void this.load(this.code);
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
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'That action failed.';
      this.error.set(message);
      this.notifications.error(message);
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

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.status.set(await this.api.productDetails(this.code!).then(d => d.status));
      this.notifications.success(successMessage);
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'That action failed.';
      this.error.set(message);
      this.notifications.error(message);
    } finally {
      this.busy.set(false);
    }
  }
}
