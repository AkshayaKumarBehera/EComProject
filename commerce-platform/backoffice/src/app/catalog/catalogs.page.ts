import { Component, ChangeDetectionStrategy, inject, signal, computed } from '@angular/core';
import { CatalogAdminApi, CatalogSummary, CatalogCategoryNode, CatalogProductRow }
  from './catalog.api';
import { FormsModule } from '@angular/forms';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { StoresAdminApi } from '../stores/stores.api';

/**
 * Every catalog on the platform, and what is in each.
 *
 * <p>The counterpart to a store's own Catalog tab. That one answers "what does
 * this storefront carry"; this one answers "what exists, and who carries it" —
 * including the case a per-store view cannot show at all, a catalog no store
 * carries, whose merchandise nothing can sell.
 *
 * <p>Drills the same way, one level at a time: catalog → category → product.
 * Fetching the tree with its products attached would mean loading the whole
 * catalogue to draw the first screen.
 */
@Component({
  selector: 'app-catalogs-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LoadingIndicatorComponent],
  templateUrl: './catalogs.page.html',
  styleUrl: './catalogs.page.scss',
})
export class CatalogsAdminPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly storesApi = inject(StoresAdminApi);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly catalogs = signal<readonly CatalogSummary[]>([]);
  protected readonly categoryTree = signal<readonly CatalogCategoryNode[]>([]);
  protected readonly products = signal<readonly CatalogProductRow[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly openCatalog = signal<CatalogSummary | null>(null);
  protected readonly openCategory = signal<CatalogCategoryNode | null>(null);

  /** The tree as indented rows — the template needs a depth to indent by. */
  protected readonly flattenedTree = computed(() => {
    const out: (CatalogCategoryNode & { depth: number })[] = [];
    const walk = (nodes: readonly CatalogCategoryNode[], depth: number) => {
      for (const node of nodes) {
        out.push({ ...node, depth });
        walk(node.children, depth + 1);
      }
    };
    walk(this.categoryTree(), 0);
    return out;
  });

  constructor() {
    void this.load();
  }

  protected async openCatalogLevel(catalog: CatalogSummary | null): Promise<void> {
    this.openCatalog.set(catalog);
    this.openCategory.set(null);
    if (!catalog) return;
    await this.run(async () =>
      this.categoryTree.set(await this.api.catalogCategories(catalog.code)));
  }

  protected async openCategoryLevel(category: CatalogCategoryNode | null): Promise<void> {
    this.openCategory.set(category);
    if (!category) return;
    // No store code: this view is platform-wide, so "live in store" has no one
    // store to be true of and the column is not shown.
    await this.run(async () =>
      this.products.set(await this.api.categoryProducts(category.code)));
  }

  private async load(): Promise<void> {
    await this.run(async () => this.catalogs.set(await this.api.allCatalogs()));
  }

  /**
   * Failure is shown rather than swallowed: an empty level and a level that
   * could not be fetched look identical otherwise, and "this catalog is empty"
   * is a conclusion somebody would act on.
   */
  private async run(load: () => Promise<void>): Promise<void> {
    this.loading.set(true);
    this.error.set(null);
    try {
      await load();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'That could not be loaded.');
    } finally {
      this.loading.set(false);
    }
  }

  // ------------------------------------------------------------------ writes

  protected readonly busy = signal(false);
  protected readonly storeCodes = signal<readonly string[]>([]);

  protected newCode = '';
  protected newName = '';
  /** Which catalog's store picker is open, by code. */
  protected readonly assigning = signal<string | null>(null);
  protected assignStore = '';
  /** Which category is being moved, by code. */
  protected readonly movingCategory = signal<string | null>(null);
  protected moveTarget = '';

  protected async createCatalog(): Promise<void> {
    if (!this.newCode.trim() || !this.newName.trim()) return;
    await this.mutate(() => this.api.createCatalog(this.newCode.trim(), this.newName.trim()),
      `Catalog ${this.newCode.trim()} created.`);
    this.newCode = '';
    this.newName = '';
  }

  protected async makeDefault(catalog: CatalogSummary): Promise<void> {
    await this.mutate(() => this.api.makeDefaultCatalog(catalog.code),
      `${catalog.name} is now the default.`);
  }

  protected async archive(catalog: CatalogSummary): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: `Archive ${catalog.name}?`,
      message: 'It stops appearing as a place to put categories. Its categories keep '
             + 'pointing at it, so nothing is lost — but nothing new can be filed here.',
      confirmLabel: 'Archive',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.mutate(() => this.api.archiveCatalog(catalog.code), `${catalog.name} archived.`);
  }

  protected openAssign(catalog: CatalogSummary): void {
    this.assigning.set(this.assigning() === catalog.code ? null : catalog.code);
    this.assignStore = '';
    if (!this.storeCodes().length) void this.loadStores();
  }

  protected async assignToStore(catalog: CatalogSummary): Promise<void> {
    if (!this.assignStore) return;
    const store = this.assignStore;
    await this.mutate(() => this.api.assignCatalogToStore(store, catalog.code),
      `${store} now carries ${catalog.name}.`);
    this.assigning.set(null);
  }

  protected async removeFromStore(catalog: CatalogSummary, storeCode: string): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: `Stop ${storeCode} carrying ${catalog.name}?`,
      message: `${catalog.productCount} product(s) become unreachable from that storefront. `
             + 'Nothing is deleted.',
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.mutate(() => this.api.removeCatalogFromStore(storeCode, catalog.code),
      `${storeCode} no longer carries ${catalog.name}.`);
  }

  protected openMove(code: string): void {
    this.movingCategory.set(this.movingCategory() === code ? null : code);
    this.moveTarget = '';
  }

  protected async moveCategory(code: string): Promise<void> {
    if (!this.moveTarget) return;
    const target = this.moveTarget;
    await this.mutate(async () => {
      await this.api.moveCategoryToCatalog(code, target);
      // Reload the tree we are looking at, not the catalog list — the moved
      // category has left it.
      const open = this.openCatalog();
      if (open) this.categoryTree.set(await this.api.catalogCategories(open.code));
    }, `${code} moved to ${target}.`);
    this.movingCategory.set(null);
  }

  /** Catalogs a category can be moved into: everything active except its current one. */
  protected readonly moveTargets = computed(() =>
    this.catalogs().filter(c => c.status === 'ACTIVE' && c.code !== this.openCatalog()?.code));

  private async loadStores(): Promise<void> {
    try {
      const page = await this.storesApi.list({ page: 0, size: 100 });
      this.storeCodes.set(page.data.map(store => store.code));
    } catch {
      // The picker is empty rather than the screen broken; the operator can
      // still see everything else on it.
      this.storeCodes.set([]);
    }
  }

  private async mutate(action: () => Promise<unknown>, success: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.notifications.success(success);
      this.catalogs.set(await this.api.allCatalogs());
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'That change was refused.';
      this.error.set(message);
      this.notifications.error(message);
    } finally {
      this.busy.set(false);
    }
  }
}
