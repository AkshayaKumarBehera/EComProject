import { Component, ChangeDetectionStrategy, inject, signal, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CatalogAdminApi, ProductDetails, Axis, Variant, GalleryItem, ProductCategoryRow,
         ProductReferenceRow, ProductAttributeRow, AttributeRequest } from '../catalog/catalog.api';
import { PricesAdminApi, AdminPriceRow, VariantPriceRow } from '../prices/prices.api';
import { StockAdminApi, ProductStockLevel } from '../stock/stock.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';
import { TabsComponent, TabItem } from '../shared/tabs/tabs';
import { formatMoney } from '../shared/money';

/**
 * Everything a product is made of, in one place.
 *
 * <p>Attributes, categories and cross-references used to live on a separate
 * "Catalog tools" page where you typed a product code to find the product you
 * were already editing — and which could not show you what that product already
 * had, because only write endpoints existed for them.
 */
const TABS: readonly TabItem[] = [
  { id: 'details', label: 'Details' },
  { id: 'attributes', label: 'Attributes' },
  { id: 'media', label: 'Media' },
  { id: 'categories', label: 'Categories' },
  { id: 'references', label: 'Cross-references' },
  { id: 'variants', label: 'Variants' },
  { id: 'stock', label: 'Stock' },
  { id: 'prices', label: 'Prices' },
  { id: 'catalog', label: 'Catalog' },
];

/** Create when the route has no `code`, edit when it does — one form either way. */
@Component({
  selector: 'app-product-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent,
           DataGridComponent, TabsComponent],
  templateUrl: './product-edit.page.html',
  styleUrl: './product-edit.page.scss',
})
export class ProductEditPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly pricesApi = inject(PricesAdminApi);
  private readonly stockApi = inject(StockAdminApi);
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

  /** The axis values that distinguish this SKU, for a single cell. */
  protected axisSummary(variant: Variant): string {
    const axes = Object.entries(variant.axes);
    return axes.length ? axes.map(([axis, value]) => `${axis}: ${value}`).join(', ') : '—';
  }

  /** One SKU, from the row's own control. */
  protected discontinue(variant: Variant): Promise<void> {
    return this.discontinueSelected([variant]);
  }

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

  // ---- prices ----
  //
  // Two kinds, and both are real. A style price sits on the product and is what
  // every variant falls back to; a variant price sits on one SKU and overrides
  // it there. A product can have either, both, or neither — SAREE-BAN-014 has
  // variants and is priced entirely at style level, so hiding the style price
  // whenever variants exist would make its real price invisible.
  //
  // So: the Prices tab owns the style price, and each variant carries its own.

  protected readonly productId = signal<string | null>(null);
  protected readonly priceRows = signal<readonly AdminPriceRow[]>([]);
  protected readonly variantPrices = signal<readonly VariantPriceRow[]>([]);
  protected readonly pricesLoading = signal(false);
  private pricesLoaded = false;

  /** Which variant's price is open for editing, if any. */
  protected readonly editingVariantId = signal<string | null>(null);
  protected editAmount: number | null = null;
  protected editMrp: number | null = null;
  protected editCurrency = 'INR';

  protected readonly priceColumns: readonly DataGridColumn<AdminPriceRow>[] = [
    { key: 'amount', label: 'Amount', align: 'end',
      render: p => formatMoney(p.amount, p.currency) },
    { key: 'mrp', label: 'MRP', align: 'end',
      render: p => p.mrp === null ? '—' : formatMoney(p.mrp, p.currency) },
    { key: 'currency', label: 'Currency' },
    { key: 'marketId', label: 'Market', render: p => p.marketId ?? 'all' },
    { key: 'minQty', label: 'Min qty', align: 'end' },
    { key: 'active', label: 'Status', cellClass: () => 'pill',
      render: p => p.active ? 'ACTIVE' : 'WITHDRAWN' },
  ];
  protected readonly priceRowKey = (p: AdminPriceRow): string => p.id;
  protected readonly priceBulkActions: readonly BulkAction<AdminPriceRow>[] = [
    { label: 'Withdraw selected', run: rows => this.withdrawSelected(rows),
      disabled: rows => rows.every(r => !r.active) },
  ];

  protected newPriceAmount: number | null = null;
  protected newPriceMrp: number | null = null;
  protected newPriceCurrency = 'INR';
  protected newPriceMarketId = '';
  protected newPriceMinQty = 1;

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

  // ---- prices ----

  /** The style price rows, which is what the Prices tab shows and edits. */
  private async loadPrices(): Promise<void> {
    const id = this.productId();
    if (!id) return;
    this.pricesLoading.set(true);
    try {
      const [style, variant] = await Promise.all([
        this.pricesApi.forProduct(id),
        this.pricesApi.forProductVariants(id),
      ]);
      this.priceRows.set(style);
      this.variantPrices.set(variant);
      this.pricesLoaded = true;
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.pricesLoading.set(false);
    }
  }

  /** A variant's own price row, if it has one. Null means it inherits the style's. */
  protected priceFor(variantId: string): VariantPriceRow | null {
    return this.variantPrices().find(p => p.variantId === variantId && p.active) ?? null;
  }

  /** The style price a variant falls back to when it has none of its own. */
  protected readonly stylePrice = computed(() =>
    this.priceRows().find(r => r.active) ?? null);

  /** What this SKU actually sells for, and whether that is its own or inherited. */
  protected effectivePrice(variantId: string): { text: string; inherited: boolean } | null {
    const own = this.priceFor(variantId);
    if (own) return { text: formatMoney(own.amount, own.currency), inherited: false };
    const style = this.stylePrice();
    if (style) return { text: formatMoney(style.amount, style.currency), inherited: true };
    return null;
  }

  protected startEditingPrice(variantId: string): void {
    const own = this.priceFor(variantId);
    this.editingVariantId.set(variantId);
    // Prefilled from the variant's own price, or from the style price it would
    // otherwise inherit — editing from the number actually in force is less
    // error-prone than editing from blank.
    const basis = own ?? this.stylePrice();
    this.editAmount = basis?.amount ?? null;
    this.editMrp = basis?.mrp ?? null;
    this.editCurrency = own?.currency ?? this.stylePrice()?.currency ?? 'INR';
  }

  protected cancelEditingPrice(): void {
    this.editingVariantId.set(null);
    this.editAmount = null;
    this.editMrp = null;
  }

  /**
   * Saves a variant's price: repricing its own row if it has one, creating an
   * override if it was inheriting the style's.
   */
  protected async saveVariantPrice(): Promise<void> {
    const variantId = this.editingVariantId();
    if (!variantId || this.editAmount === null || this.busy()) return;
    const own = this.priceFor(variantId);
    this.busy.set(true);
    try {
      if (own) {
        // The row carries the version it was loaded with, so this cannot
        // overwrite a correction somebody made after the screen rendered.
        await this.pricesApi.reprice(own.id, own.version, this.editAmount,
                                     this.editMrp ?? undefined);
      } else {
        await this.pricesApi.createForVariant(variantId, {
          amount: this.editAmount,
          mrp: this.editMrp ?? undefined,
          currency: this.editCurrency.trim(),
          minQty: 1,
        });
      }
      this.notifications.success(own ? 'Price updated.' : 'Price set for this SKU.');
      this.cancelEditingPrice();
      this.pricesLoaded = false;
      await this.loadPrices();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  /** Adds a style price — what every variant without its own will fall back to. */
  protected async createPrice(): Promise<void> {
    const id = this.productId();
    if (!id || this.newPriceAmount === null || this.busy()) return;
    this.busy.set(true);
    try {
      await this.pricesApi.createForProduct(id, {
        amount: this.newPriceAmount,
        mrp: this.newPriceMrp ?? undefined,
        currency: this.newPriceCurrency.trim(),
        marketId: this.newPriceMarketId.trim() || undefined,
        minQty: this.newPriceMinQty,
      });
      this.newPriceAmount = null;
      this.newPriceMrp = null;
      this.notifications.success('Price created.');
      this.pricesLoaded = false;
      await this.loadPrices();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async withdrawSelected(rows: readonly AdminPriceRow[]): Promise<void> {
    if (rows.length === 0) return;
    const confirmed = await this.confirmation.confirm({
      title: 'Withdraw the selected price(s)?',
      message: 'They stop applying immediately. What they charged stays on record.',
      confirmLabel: 'Withdraw',
      tone: 'danger',
    });
    if (!confirmed) return;
    try {
      // Each row carries the version it was loaded with, so a withdrawal
      // cannot end a price somebody corrected after this screen rendered.
      await Promise.all(rows.map(r => this.pricesApi.withdraw(r.id, r.version)));
      this.notifications.success('Price(s) withdrawn.');
      this.pricesLoaded = false;
      await this.loadPrices();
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
    this.productId.set(detail.id);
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

  // ------------------------------------------------------------------ tabs

  protected readonly tabs = TABS;
  protected readonly activeTab = signal('details');

  protected readonly productCategories = signal<readonly ProductCategoryRow[]>([]);
  protected readonly references = signal<readonly ProductReferenceRow[]>([]);
  protected readonly attributes = signal<readonly ProductAttributeRow[]>([]);
  protected readonly compositionLoading = signal(false);

  protected attrCode = '';
  protected attrType: AttributeRequest['type'] = 'OPTION';
  protected attrValue = '';
  protected newCategory = '';
  protected refTarget = '';
  protected refType = 'SIMILAR';

  /**
   * The catalogs this product is in, and why.
   *
   * <p>Derived rather than fetched: a product has no catalog of its own, it is
   * in one because a category it sits in belongs to that catalog. Naming the
   * categories is what makes the answer checkable — otherwise "Apparel" is a
   * claim with nothing behind it.
   */
  protected readonly catalogsOfProduct = computed(() => {
    const byCatalog = new Map<string, { code: string; name: string; viaCategories: string[] }>();
    for (const category of this.productCategories()) {
      const entry = byCatalog.get(category.catalogCode)
        ?? { code: category.catalogCode, name: category.catalogName, viaCategories: [] };
      entry.viaCategories.push(category.name);
      byCatalog.set(category.catalogCode, entry);
    }
    return [...byCatalog.values()];
  });

  protected selectTab(id: string): void {
    this.activeTab.set(id);
    // Categories, cross-references and attributes come from one load: the
    // Catalog tab is computed from the categories, so fetching them separately
    // would mean two round trips for one answer.
    const needsComposition = ['attributes', 'categories', 'references', 'catalog'];
    if (needsComposition.includes(id) && !this.compositionLoaded) void this.loadComposition();
    if (id === 'stock' && !this.stockLoaded) void this.loadStock();
    // Variants show each SKU's price, so both tabs need the same load.
    if ((id === 'prices' || id === 'variants') && !this.pricesLoaded) void this.loadPrices();
  }

  private compositionLoaded = false;

  private async loadComposition(): Promise<void> {
    if (!this.code) return;
    this.compositionLoading.set(true);
    try {
      const [categories, references, attributes] = await Promise.all([
        this.api.productCategories(this.code),
        this.api.productReferences(this.code),
        this.api.productAttributes(this.code),
      ]);
      this.productCategories.set(categories);
      this.references.set(references);
      this.attributes.set(attributes);
      this.compositionLoaded = true;
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.compositionLoading.set(false);
    }
  }

  protected async addToCategory(): Promise<void> {
    if (!this.code || !this.newCategory.trim()) return;
    await this.mutateComposition(
      () => this.api.addCategory(this.code!, this.newCategory.trim()),
      `Added to ${this.newCategory.trim()}.`);
    this.newCategory = '';
  }

  protected async addReference(): Promise<void> {
    if (!this.code || !this.refTarget.trim()) return;
    await this.mutateComposition(
      () => this.api.addReference(this.code!, this.refTarget.trim(), this.refType, 0),
      'Reference added.');
    this.refTarget = '';
  }

  protected async removeReference(reference: ProductReferenceRow): Promise<void> {
    if (!this.code) return;
    await this.mutateComposition(
      () => this.api.removeReference(this.code!, reference.targetCode,
                                     reference.referenceType, reference.position),
      'Reference removed.');
  }

  protected async saveAttribute(): Promise<void> {
    if (!this.code || !this.attrCode.trim()) return;
    const value = this.attrValue.trim();
    // Replaces rather than appends. Appending from a form with one value box is
    // how an attribute quietly ends up with the same option three times.
    const request: AttributeRequest = this.attrType === 'OPTION' ? { type: 'OPTION', optionCode: value }
      : this.attrType === 'NUMBER' ? { type: 'NUMBER', number: Number(value) }
      : this.attrType === 'FLAG'   ? { type: 'FLAG', flag: value === 'true' }
      : this.attrType === 'DATE'   ? { type: 'DATE', date: value }
      : { type: 'TEXT', text: value };
    await this.mutateComposition(
      () => this.api.replaceAttribute(this.code!, this.attrCode.trim(), request),
      'Attribute saved.');
    this.attrValue = '';
  }

  private async mutateComposition(action: () => Promise<void>, success: string): Promise<void> {
    this.busy.set(true);
    try {
      await action();
      this.notifications.success(success);
      this.compositionLoaded = false;
      await this.loadComposition();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  // ----------------------------------------------------------------- stock
  //
  // Every warehouse holding any variant of this product. One call, not one per
  // SKU: a style in five sizes and three colours is fifteen variants.

  protected readonly stockLevels = signal<readonly ProductStockLevel[]>([]);
  protected readonly stockLoading = signal(false);
  private stockLoaded = false;

  /** On hand across every warehouse, so the tab can say something before the table. */
  protected readonly stockTotals = computed(() => {
    const rows = this.stockLevels();
    return {
      onHand: rows.reduce((sum, r) => sum + r.quantityOnHand, 0),
      reserved: rows.reduce((sum, r) => sum + r.quantityReserved, 0),
      available: rows.reduce((sum, r) => sum + r.quantityAvailable, 0),
      warehouses: new Set(rows.map(r => r.warehouseId)).size,
    };
  });

  private async loadStock(): Promise<void> {
    if (!this.code) return;
    this.stockLoading.set(true);
    try {
      this.stockLevels.set(await this.stockApi.levelsForProduct(this.code));
      this.stockLoaded = true;
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.stockLoading.set(false);
    }
  }
}
