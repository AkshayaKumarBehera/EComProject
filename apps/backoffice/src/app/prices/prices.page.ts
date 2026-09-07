import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PricesAdminApi, PriceRequest, AdminPriceRow, BulkPriceRow, BulkPriceResult } from './prices.api';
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
      storeId: this.storeId.trim() || undefined, segmentId: this.segmentId.trim() || undefined,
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

  protected async reprice(): Promise<void> {
    if (!this.priceRowId.trim() || this.repriceAmount === null || this.busy()) return;
    await this.run(async () => {
      await this.api.reprice(this.priceRowId.trim(), this.repriceAmount!, this.repriceMrp ?? undefined);
      await this.loadRows();
    }, 'Price row updated.');
  }

  protected async withdraw(): Promise<void> {
    if (!this.priceRowId.trim() || this.busy()) return;
    await this.run(async () => {
      await this.api.withdraw(this.priceRowId.trim());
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

      this.bulkResults.set(await this.api.bulkImport(rows, this.bulkCurrency.trim() || 'INR'));
      await this.loadRows();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'Could not import that file.');
    } finally {
      this.bulkBusy.set(false);
      input.value = '';
    }
  }

  private async run(action: () => Promise<void>, confirmation: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    this.status.set(null);
    try {
      await action();
      this.status.set(confirmation);
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'That action failed.');
    } finally {
      this.busy.set(false);
    }
  }
}
