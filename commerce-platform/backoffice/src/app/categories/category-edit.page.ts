import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CatalogAdminApi, AdminCategoryView, CatalogSummary } from '../catalog/catalog.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

/** Create when the route has no `code`, edit when it does — mirrors `ProductEditPageComponent`. */
@Component({
  selector: 'app-category-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './category-edit.page.html',
  styleUrl: './category-edit.page.scss',
})
export class CategoryEditPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly view = signal<AdminCategoryView | null>(null);

  protected newCode = '';
  protected name = '';
  protected description = '';
  protected parentCode = '';
  protected newParentCode = '';

  /**
   * Which catalog a new category goes in.
   *
   * <p>Offered because without it everything created here landed in the default
   * catalog and could only be moved out afterwards — which is how an electronics
   * category ended up needing SQL to reach the electronics catalog.
   */
  protected catalogCode = '';
  protected readonly catalogs = signal<readonly CatalogSummary[]>([]);

  constructor() {
    if (this.code) void this.load();
    if (this.isNew) void this.loadCatalogs();
  }

  private async loadCatalogs(): Promise<void> {
    try {
      const all = await this.api.allCatalogs();
      this.catalogs.set(all.filter(c => c.status === 'ACTIVE'));
      this.catalogCode = all.find(c => c.defaultCatalog)?.code ?? '';
    } catch {
      // The picker is absent rather than the form broken; omitting a catalog
      // still lands the category in the default one, which is the old behaviour.
      this.catalogs.set([]);
    }
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      if (this.isNew) {
        await this.api.createCategory(this.newCode.trim(), this.name.trim(),
          this.description.trim() || null, this.parentCode.trim() || null,
          this.catalogCode || null);
        this.notifications.success('Category created.');
        void this.router.navigate(['/categories', this.newCode.trim()]);
      } else {
        await this.api.renameCategory(this.code!, this.name.trim(), this.description.trim() || null);
        this.notifications.success('Category saved.');
        await this.load();
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async archive(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Archive this category?',
      message: 'It disappears from the menu; products assigned to it keep their assignment.',
      confirmLabel: 'Archive',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.api.archiveCategory(this.code!);
      this.notifications.success('Category archived.');
      await this.load();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async addParent(): Promise<void> {
    if (!this.newParentCode.trim()) return;
    this.busy.set(true);
    try {
      await this.api.addCategoryParent(this.code!, this.newParentCode.trim());
      this.newParentCode = '';
      this.notifications.success('Parent added.');
      await this.load();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async removeParent(parentCode: string): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.removeCategoryParent(this.code!, parentCode);
      this.notifications.success('Parent removed.');
      await this.load();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async load(): Promise<void> {
    const all = await this.api.listCategories();
    const found = all.find(c => c.code === this.code) ?? null;
    this.view.set(found);
    if (found) {
      this.name = found.name;
      this.description = found.description ?? '';
    }
    this.loading.set(false);
  }

  private reportFailure(failure: unknown): void {
    const problem = failure as { error?: { detail?: string } };
    const message = problem?.error?.detail ?? 'That action failed.';
    this.error.set(message);
    this.notifications.error(message);
  }
}
