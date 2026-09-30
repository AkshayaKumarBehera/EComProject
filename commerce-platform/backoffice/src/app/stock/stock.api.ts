import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface AdminStockLevel {
  readonly warehouseId: string;
  readonly warehouseCode: string | null;
  readonly warehouseName: string | null;
  readonly quantityOnHand: number;
  readonly quantityReserved: number;
  readonly safetyStock: number;
  readonly quantityAvailable: number;
}

/**
 * Mirrors `InventoryService.ProductStockLevel` — one variant in one warehouse.
 *
 * <p>The row is a variant in a warehouse rather than a product in one, because a
 * product's stock is the stock of its SKUs. Summing to the product would hide a
 * style that looks well stocked because one size is.
 */
export interface ProductStockLevel {
  readonly variantId: string;
  readonly sku: string;
  readonly warehouseId: string;
  readonly warehouseCode: string | null;
  readonly warehouseName: string | null;
  /** An inactive warehouse still holds what it holds; nothing is sold from it. */
  readonly warehouseActive: boolean;
  readonly quantityOnHand: number;
  readonly quantityReserved: number;
  readonly safetyStock: number;
  /** On hand minus reserved minus safety. Negative means more was sold than counted. */
  readonly quantityAvailable: number;
}

@Injectable({ providedIn: 'root' })
export class StockAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/stock';

  /** Every warehouse holding any variant of this product, in one call. */
  levelsForProduct(productCode: string): Promise<ProductStockLevel[]> {
    return firstValueFrom(
      this.http.get<ProductStockLevel[]>(`${this.base}/products/${productCode}`));
  }

  levels(variantId: string): Promise<AdminStockLevel[]> {
    return firstValueFrom(this.http.get<AdminStockLevel[]>(`${this.base}/variants/${variantId}`));
  }

  receive(variantId: string, warehouseId: string, quantity: number, reference?: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/variants/${variantId}/receipts`,
      { warehouseId, quantity, reference }));
  }

  count(variantId: string, warehouseId: string, counted: number, reason?: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/variants/${variantId}/counts`,
      { warehouseId, counted, reason }));
  }

  setSafetyStock(variantId: string, warehouseId: string, safetyStock: number): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/variants/${variantId}/safety-stock`,
      { warehouseId, safetyStock }));
  }
}
