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

@Injectable({ providedIn: 'root' })
export class StockAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/stock';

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
