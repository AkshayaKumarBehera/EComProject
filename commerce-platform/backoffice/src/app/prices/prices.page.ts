import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { formatMoney } from '../shared/money';
import { FormsModule } from '@angular/forms';
import {
  PricesAdminApi, PriceRequest, AdminPriceRow, BulkPriceRow, BulkPriceResult,
  AdminPriceList, AdminFxRate, AdminRoundingRule, FxGenerationPreview,
  PriceListRequest, FxRateRequest, RoundingRuleRequest, AdminContextualPriceEntry,
  ContextualPriceEntryRequest,
} from './prices.api';
import { ProductApi, ProductDetail } from '../features/product/product.api';
import { toCsv, downloadText, parseCsv } from '../shared/csv';

/**
 * The lookup panel goes through the public storefront API for the richer
 * detail (variants, gallery, current price range) — that only resolves
 * published products, which the admin price-row list underneath does not
 * depend on: it lists every row ever written for whatever id is selected,
 * published or not.
 */
@Component({
  selector: 'app-prices-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './prices.page.html',
  styleUrl: './prices.page.scss',
})
export class PricesAdminPageComponent {

  private readonly api = inject(PricesAdminApi);
  private readonly products = inject(ProductApi);

  protected productCode = '';
  protected readonly lookedUp = signal<ProductDetail | null>(null);
  protected readonly status = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly rows = signal<AdminPriceRow[] | null>(null);
  protected targetId = ''; // a variantId or productId, filled from the lookup or typed
  protected targetKind: 'variant' | 'product' = 'variant';
  protected amount: number | null = null;
  protected mrp: number | null = null;
  protected currency = 'INR';
  protected storeId = '';
  protected marketId = '';
  protected segmentId = '';
  protected minQty = 1;
  protected validFrom = '';
  protected validTo = '';

  protected priceRowId = '';
  protected repriceAmount: number | null = null;
  protected repriceMrp: number | null = null;

  protected readonly bulkBusy = signal(false);
  protected readonly bulkResults = signal<readonly BulkPriceResult[] | null>(null);
  protected bulkCurrency = 'INR';
  protected bulkMarketId = '';

  protected readonly priceLists = signal<readonly AdminPriceList[]>([]);
  protected readonly fxRates = signal<readonly AdminFxRate[]>([]);
  protected readonly roundingRules = signal<readonly AdminRoundingRule[]>([]);
  protected readonly fxPreview = signal<FxGenerationPreview | null>(null);
  protected readonly contextualEntries = signal<readonly AdminContextualPriceEntry[]>([]);

  protected listCode = '';
  protected listName = '';
  protected listCurrency = 'INR';
  protected listStoreId = '';
  protected listWebsiteMarketId = '';
  protected listMarketId = '';
  protected listPriceType: 'MARKET' | 'STANDARD' | 'FX_FALLBACK' = 'MARKET';
  protected listPriority = 0;
  protected listPromotionPolicy: 'ALLOW_PROMOTIONS' | 'NO_PROMOTIONS' | 'SELECTED_PROMOTIONS_ONLY' = 'ALLOW_PROMOTIONS';
  protected listFxFallback = false;
  protected listValidFrom = '';
  protected listValidTo = '';

  protected entryPriceListId = '';
  protected entryTargetKind: 'variant' | 'product' = 'variant';
  protected entryTargetId = '';
  protected entryListPrice: number | null = null;
  protected entrySellingPrice: number | null = null;
  protected entryMinQuantity = 1;
  protected entryMaxQuantity: number | null = null;
  protected entrySource: 'MANUAL' | 'IMPORT' | 'CONTRACT' | 'ERP' | 'EXTERNAL' = 'MANUAL';
  protected entryValidFrom = '';
  protected entryValidTo = '';

  protected fxBaseCurrency = 'INR';
  protected fxTargetCurrency = 'USD';
  protected fxRate: number | null = null;
  protected fxProvider = 'MANUAL';
  protected fxRateTimestamp = '';
  protected fxValidFrom = '';
  protected fxValidTo = '';

  protected ruleCode = '';
  protected ruleCurrency = 'USD';
  protected ruleMarketId = '';
  protected ruleStrategy: 'NORMAL_DECIMAL' | 'WHOLE_NUMBER' | 'END_99' | 'END_95' | 'CUSTOM' = 'NORMAL_DECIMAL';
  protected ruleRoundingMode = 'HALF_UP';
  protected ruleDecimalPlaces = 2;
  protected ruleEndingValue: number | null = null;
  protected rulePriority = 0;

  protected fxSourcePriceEntryId = '';
  protected fxTargetPriceListId = '';
  protected fxReplaceExisting = false;

  constructor() {
    void this.loadPricingConfiguration();
  }

  protected async lookUp(): Promise<void> {
    if (!this.productCode.trim()) return;
    this.error.set(null);
    try {
      this.lookedUp.set(await this.products.detail(this.productCode.trim()));
    } catch {
      this.lookedUp.set(null);
      this.error.set('No such product code.');
    }
  }

  protected useVariant(id: string): void {
    this.targetKind = 'variant';
    this.targetId = id;
    void this.loadRows();
  }

  protected useProduct(): void {
    const product = this.lookedUp();
    if (!product) return;
    this.targetKind = 'product';
    this.targetId = product.product.id;
    void this.loadRows();
  }

  protected async loadRows(): Promise<void> {
    const id = this.targetId.trim();
    if (!id) return;
    this.rows.set(this.targetKind === 'variant'
      ? await this.api.forVariant(id)
      : await this.api.forProduct(id));
  }

  protected useRow(row: AdminPriceRow): void {
    this.priceRowId = row.id;
    this.repriceAmount = row.amount;
    this.repriceMrp = row.mrp;
  }

  protected async createPrice(): Promise<void> {
    if (!this.targetId.trim() || this.amount === null || this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    this.status.set(null);
    const request: PriceRequest = {
      amount: this.amount, mrp: this.mrp ?? undefined, currency: this.currency.trim(),
      storeId: this.storeId.trim() || undefined, marketId: this.marketId.trim() || undefined,
      segmentId: this.segmentId.trim() || undefined,
      minQty: this.minQty || 1,
      validFrom: this.validFrom ? new Date(this.validFrom).toISOString() : undefined,
      validTo: this.validTo ? new Date(this.validTo).toISOString() : undefined,
    };
    try {
      const priceRowId = this.targetKind === 'variant'
        ? await this.api.createForVariant(this.targetId.trim(), request)
        : await this.api.createForProduct(this.targetId.trim(), request);
      this.status.set(`Price created — row ${priceRowId}`);
      await this.loadRows();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'Could not create that price.');
    } finally {
      this.busy.set(false);
    }
  }

  /**
   * The version of a row currently on screen, or null if it is not.
   *
   * <p>The id field above is free text, so an operator can name a row they have
   * never looked at. Writing that would mean overwriting a price sight unseen —
   * which is the thing the version check exists to prevent, so a version is only
   * ever taken from a row that was actually loaded, never fetched to satisfy the
   * check.
   */
  private versionOf(priceRowId: string): number | null {
    return this.rows()?.find(row => row.id === priceRowId)?.version ?? null;
  }

  private readonly loadFirst =
    'Load that price row first — repricing needs the version you last saw.';

  protected async reprice(): Promise<void> {
    if (!this.priceRowId.trim() || this.repriceAmount === null || this.busy()) return;
    const version = this.versionOf(this.priceRowId.trim());
    if (version === null) { this.error.set(this.loadFirst); return; }
    await this.run(async () => {
      await this.api.reprice(this.priceRowId.trim(), version, this.repriceAmount!,
        this.repriceMrp ?? undefined);
      await this.loadRows();
    }, 'Price row updated.');
  }

  protected async withdraw(): Promise<void> {
    if (!this.priceRowId.trim() || this.busy()) return;
    const version = this.versionOf(this.priceRowId.trim());
    if (version === null) { this.error.set(this.loadFirst); return; }
    await this.run(async () => {
      await this.api.withdraw(this.priceRowId.trim(), version);
      await this.loadRows();
    }, 'Price row withdrawn.');
  }

  protected bulkSuccessCount(results: readonly BulkPriceResult[]): number {
    return results.filter(r => r.success).length;
  }

  protected async exportCsv(): Promise<void> {
    const rows = await this.api.exportCatalog(this.bulkCurrency.trim() || 'INR');
    const csv = toCsv(['sku', 'productCode', 'productName', 'variantStatus', 'amount', 'mrp'], rows);
    downloadText(`prices-${this.bulkCurrency}-${new Date().toISOString().slice(0, 10)}.csv`, csv);
  }

  protected async importCsv(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file || this.bulkBusy()) return;

    this.bulkBusy.set(true);
    this.bulkResults.set(null);
    try {
      const text = await file.text();
      const table = parseCsv(text);
      const header = table[0]?.map(h => h.toLowerCase()) ?? [];
      const dataRows = header[0] === 'sku' ? table.slice(1) : table;

      const rows: BulkPriceRow[] = dataRows
        .filter(cells => cells.some(c => c.length > 0))
        .map(cells => ({
          sku: cells[0] ?? '',
          amount: Number(cells[1]),
          mrp: cells[2] ? Number(cells[2]) : undefined,
        }));

      this.bulkResults.set(await this.api.bulkImport(
        rows, this.bulkCurrency.trim() || 'INR', this.bulkMarketId.trim() || undefined));
      await this.loadRows();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'Could not import that file.');
    } finally {
      this.bulkBusy.set(false);
      input.value = '';
    }
  }

  protected async loadPricingConfiguration(): Promise<void> {
    this.error.set(null);
    try {
      const [lists, rates, rules] = await Promise.all([
        this.api.priceLists(), this.api.fxRates(), this.api.roundingRules(),
      ]);
      this.priceLists.set(lists);
      this.fxRates.set(rates);
      this.roundingRules.set(rules);
    } catch (failure: unknown) {
      this.error.set(this.problemDetail(failure, 'Could not load pricing configuration.'));
    }
  }

  protected async createPriceList(): Promise<void> {
    if (!this.listCode.trim() || !this.listName.trim() || this.busy()) return;
    const request: PriceListRequest = {
      code: this.listCode.trim(), name: this.listName.trim(), currency: this.listCurrency.trim(),
      priceType: this.listPriceType,
      promotionPolicy: this.listPromotionPolicy, priority: this.listPriority,
      fxFallbackEnabled: this.listFxFallback,
      storeId: this.optional(this.listStoreId), websiteMarketId: this.optional(this.listWebsiteMarketId),
      marketId: this.optional(this.listMarketId),
      validFrom: this.instant(this.listValidFrom), validTo: this.instant(this.listValidTo),
    };
    await this.run(async () => {
      const id = await this.api.createPriceList(request);
      await this.loadPricingConfiguration();
      this.status.set(`Price list created in DRAFT — ${id}`);
    }, 'Price list created.');
  }

  protected async setPriceListStatus(list: AdminPriceList, status: string): Promise<void> {
    await this.run(async () => {
      await this.api.setPriceListStatus(list, status);
      await this.loadPricingConfiguration();
    }, `Price list ${status.toLowerCase()}.`);
  }

  protected async loadContextualEntries(): Promise<void> {
    if (!this.entryPriceListId.trim()) return;
    await this.run(async () => {
      this.contextualEntries.set(await this.api.entriesForPriceList(this.entryPriceListId.trim()));
    }, 'Price entries loaded.');
  }

  protected usePriceList(list: AdminPriceList): void {
    this.entryPriceListId = list.id;
    this.fxTargetPriceListId = list.id;
    void this.loadContextualEntries();
  }

  protected async createContextualEntry(): Promise<void> {
    if (!this.entryPriceListId.trim() || !this.entryTargetId.trim()
        || this.entrySellingPrice === null || this.busy()) return;
    const request: ContextualPriceEntryRequest = {
      priceListId: this.entryPriceListId.trim(),
      variantId: this.entryTargetKind === 'variant' ? this.entryTargetId.trim() : undefined,
      productId: this.entryTargetKind === 'product' ? this.entryTargetId.trim() : undefined,
      minQuantity: this.entryMinQuantity || 1,
      maxQuantity: this.entryMaxQuantity ?? undefined,
      listPrice: this.entryListPrice ?? undefined,
      sellingPrice: this.entrySellingPrice,
      source: this.entrySource,
      validFrom: this.instant(this.entryValidFrom),
      validTo: this.instant(this.entryValidTo),
    };
    await this.run(async () => {
      const id = await this.api.createContextualEntry(request);
      this.fxSourcePriceEntryId = id;
      this.contextualEntries.set(await this.api.entriesForPriceList(request.priceListId));
    }, 'Contextual price entry created.');
  }

  protected async createFxRate(): Promise<void> {
    if (this.fxRate === null || !this.fxValidFrom || this.busy()) return;
    const request: FxRateRequest = {
      baseCurrency: this.fxBaseCurrency.trim(), targetCurrency: this.fxTargetCurrency.trim(),
      rate: this.fxRate, provider: this.optional(this.fxProvider),
      rateTimestamp: this.instant(this.fxRateTimestamp), validFrom: this.instant(this.fxValidFrom)!,
      validTo: this.instant(this.fxValidTo),
    };
    await this.run(async () => {
      await this.api.createFxRate(request);
      await this.loadPricingConfiguration();
    }, 'FX rate created and active.');
  }

  protected async setFxRateStatus(rate: AdminFxRate, status: string): Promise<void> {
    await this.run(async () => {
      await this.api.setFxRateStatus(rate, status);
      await this.loadPricingConfiguration();
    }, `FX rate ${status.toLowerCase()}.`);
  }

  protected async createRoundingRule(): Promise<void> {
    if (!this.ruleCode.trim() || this.busy()) return;
    const request: RoundingRuleRequest = {
      code: this.ruleCode.trim(), currency: this.optional(this.ruleCurrency),
      marketId: this.optional(this.ruleMarketId), strategy: this.ruleStrategy,
      roundingMode: this.ruleRoundingMode, decimalPlaces: this.ruleDecimalPlaces,
      endingValue: this.ruleEndingValue ?? undefined, priority: this.rulePriority,
    };
    await this.run(async () => {
      await this.api.createRoundingRule(request);
      await this.loadPricingConfiguration();
    }, 'Rounding rule created and active.');
  }

  protected async setRoundingRuleStatus(rule: AdminRoundingRule, status: string): Promise<void> {
    await this.run(async () => {
      await this.api.setRoundingRuleStatus(rule, status);
      await this.loadPricingConfiguration();
    }, `Rounding rule ${status.toLowerCase()}.`);
  }

  protected async previewGeneratedPrice(): Promise<void> {
    if (!this.fxSourcePriceEntryId.trim() || !this.fxTargetPriceListId.trim() || this.busy()) return;
    await this.run(async () => {
      this.fxPreview.set(await this.api.previewFxPrice(this.fxGenerationRequest()));
    }, 'FX price preview calculated. No price was saved.');
  }

  protected async generatePrice(): Promise<void> {
    if (!this.fxPreview() || this.busy()) return;
    const preview = this.fxPreview()!;
    if (preview.sourcePriceEntryId !== this.fxSourcePriceEntryId.trim()
        || preview.targetPriceListId !== this.fxTargetPriceListId.trim()) {
      this.fxPreview.set(null);
      this.error.set('The source or target changed. Preview the price again before generating.');
      return;
    }
    await this.run(async () => {
      const id = await this.api.generateFxPrice(this.fxGenerationRequest());
      this.fxPreview.set(null);
      this.status.set(`FX-derived price generated — ${id}`);
    }, 'FX-derived price generated. Its availability follows the target Price List status.');
  }

  private fxGenerationRequest() {
    return {
      sourcePriceEntryId: this.fxSourcePriceEntryId.trim(),
      targetPriceListId: this.fxTargetPriceListId.trim(),
      replaceExistingFxDerived: this.fxReplaceExisting,
    };
  }

  private optional(value: string): string | undefined {
    return value.trim() || undefined;
  }

  private instant(value: string): string | undefined {
    return value ? new Date(value).toISOString() : undefined;
  }

  private problemDetail(failure: unknown, fallback: string): string {
    const problem = failure as { error?: { detail?: string } };
    return problem?.error?.detail ?? fallback;
  }

  private async run(action: () => Promise<void>, confirmation: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    this.status.set(null);
    try {
      await action();
      this.status.set(confirmation);
    } catch (failure: unknown) {
      this.error.set(this.problemDetail(failure, 'That action failed.'));
    } finally {
      this.busy.set(false);
    }
  }

  /** Each row in the currency it is denominated in, not the operator's own. */
  protected readonly money = formatMoney;
}
