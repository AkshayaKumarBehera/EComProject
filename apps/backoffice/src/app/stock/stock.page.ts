import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StockAdminApi, AdminStockLevel } from './stock.api';
import { ProductApi, ProductDetail } from '../features/product/product.api';
import { WarehousesAdminApi, WarehouseView } from '../warehouses/warehouses.api';

@Component({
  selector: 'app-stock-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './stock.page.html',
  styleUrl: './stock.page.scss',
})
export class StockAdminPageComponent {

  private readonly api = inject(StockAdminApi);
  private readonly products = inject(ProductApi);
  private readonly warehousesApi = inject(WarehousesAdminApi);

  protected productCode = '';
  protected readonly lookedUp = signal<ProductDetail | null>(null);
  protected readonly status = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly warehouses = signal<readonly WarehouseView[]>([]);
  protected readonly levels = signal<AdminStockLevel[] | null>(null);
  protected variantId = '';
  protected warehouseId = '';

  constructor() {
    void this.warehousesApi.list().then(list => this.warehouses.set(list));
  }

  protected receiveQuantity: number | null = null;
  protected receiveReference = '';

  protected countValue: number | null = null;
  protected countReason = '';

  protected safetyStock: number | null = null;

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
    this.variantId = id;
    void this.loadLevels();
  }

  protected useWarehouse(level: AdminStockLevel): void {
    this.warehouseId = level.warehouseId;
    this.safetyStock = level.safetyStock;
  }

  protected async loadLevels(): Promise<void> {
    const id = this.variantId.trim();
    if (!id) return;
    this.levels.set(await this.api.levels(id));
  }

  protected async receive(): Promise<void> {
    if (!this.variantId.trim() || !this.warehouseId.trim() || !this.receiveQuantity) return;
    await this.run(async () => {
      await this.api.receive(this.variantId.trim(), this.warehouseId.trim(),
        this.receiveQuantity!, this.receiveReference.trim() || undefined);
      await this.loadLevels();
    }, 'Stock received.');
  }

  protected async count(): Promise<void> {
    if (!this.variantId.trim() || !this.warehouseId.trim() || this.countValue === null) return;
    await this.run(async () => {
      await this.api.count(this.variantId.trim(), this.warehouseId.trim(),
        this.countValue!, this.countReason.trim() || undefined);
      await this.loadLevels();
    }, 'Count recorded.');
  }

  protected async saveSafetyStock(): Promise<void> {
    if (!this.variantId.trim() || !this.warehouseId.trim() || this.safetyStock === null) return;
    await this.run(async () => {
      await this.api.setSafetyStock(this.variantId.trim(), this.warehouseId.trim(), this.safetyStock!);
      await this.loadLevels();
    }, 'Safety stock updated.');
  }

  private async run(action: () => Promise<void>, confirmation: string): Promise<void> {
    if (this.busy()) return;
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
