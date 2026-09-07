import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface PriceRequest {
  readonly amount: number;
  readonly mrp?: number;
  readonly currency: string;
  readonly storeId?: string;
  readonly segmentId?: string;
  readonly minQty?: number;
  readonly validFrom?: string;
  readonly validTo?: string;
}

export interface AdminPriceRow {
  readonly id: string;
  readonly amount: number;
  readonly mrp: number | null;
  readonly currency: string;
  readonly storeId: string | null;
  readonly segmentId: string | null;
  readonly minQty: number;
  readonly validFrom: string | null;
  readonly validTo: string | null;
  readonly active: boolean;
}

/** Mirrors `PriceMaintenanceService.CatalogPriceRow` — a repricing worksheet row. */
export interface CatalogPriceRow {
  readonly sku: string;
  readonly productCode: string;
  readonly productName: string;
  readonly variantStatus: string;
  readonly amount: number | null;
  readonly mrp: number | null;
}

export interface BulkPriceRow {
  readonly sku: string;
  readonly amount: number;
  readonly mrp?: number;
}

/** Mirrors `PriceAdminController.BulkPriceResult` — one outcome per row, never an all-or-nothing failure. */
export interface BulkPriceResult {
  readonly sku: string;
  readonly success: boolean;
  readonly error: string | null;
}

@Injectable({ providedIn: 'root' })
export class PricesAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/prices';

  forVariant(variantId: string): Promise<AdminPriceRow[]> {
    return firstValueFrom(this.http.get<AdminPriceRow[]>(`${this.base}/variants/${variantId}`));
  }

  forProduct(productId: string): Promise<AdminPriceRow[]> {
    return firstValueFrom(this.http.get<AdminPriceRow[]>(`${this.base}/products/${productId}`));
  }

  createForVariant(variantId: string, request: PriceRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceRowId: string }>(`${this.base}/variants/${variantId}`,
      request)).then(r => r.priceRowId);
  }

  createForProduct(productId: string, request: PriceRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceRowId: string }>(`${this.base}/products/${productId}`,
      request)).then(r => r.priceRowId);
  }

  reprice(priceRowId: string, amount: number, mrp?: number): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${priceRowId}`, { amount, mrp }));
  }

  withdraw(priceRowId: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${priceRowId}/withdraw`, {}));
  }

  exportCatalog(currency = 'INR'): Promise<CatalogPriceRow[]> {
    return firstValueFrom(this.http.get<CatalogPriceRow[]>(`${this.base}/export`, { params: { currency } }));
  }

  bulkImport(rows: readonly BulkPriceRow[], currency = 'INR'): Promise<BulkPriceResult[]> {
    return firstValueFrom(this.http.post<BulkPriceResult[]>(`${this.base}/bulk-import`, rows,
      { params: { currency } }));
  }
}
