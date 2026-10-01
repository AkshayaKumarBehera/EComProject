import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface PriceRequest {
  readonly amount: number;
  readonly mrp?: number;
  readonly currency: string;
  readonly storeId?: string;
  readonly marketId?: string;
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
  readonly marketId: string | null;
  readonly segmentId: string | null;
  readonly minQty: number;
  readonly validFrom: string | null;
  readonly validTo: string | null;
  readonly active: boolean;
  /** The row as loaded. Sent back on write so a stale screen cannot overwrite a newer edit. */
  readonly version: number;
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

export type CustomerPriceType = 'B2C' | 'B2B';
export type PromotionPolicy = 'ALLOW_PROMOTIONS' | 'NO_PROMOTIONS' | 'SELECTED_PROMOTIONS_ONLY';

export interface PriceListRequest {
  readonly code: string;
  readonly name: string;
  readonly storeId?: string;
  readonly websiteMarketId?: string;
  readonly marketId?: string;
  readonly currency: string;
  readonly priceType: string;
  readonly promotionPolicy: PromotionPolicy;
  readonly priority: number;
  readonly fxFallbackEnabled: boolean;
  readonly validFrom?: string;
  readonly validTo?: string;
}

export interface AdminPriceList extends PriceListRequest {
  readonly id: string;
  readonly status: string;
  readonly version: number;
}

export interface ContextualPriceEntryRequest {
  readonly priceListId: string;
  readonly variantId?: string;
  readonly productId?: string;
  readonly minQuantity: number;
  readonly maxQuantity?: number;
  readonly listPrice?: number;
  readonly sellingPrice: number;
  readonly source: 'MANUAL' | 'IMPORT' | 'CONTRACT' | 'ERP' | 'EXTERNAL';
  readonly validFrom?: string;
  readonly validTo?: string;
}

export interface AdminContextualPriceEntry extends ContextualPriceEntryRequest {
  readonly id: string;
  readonly currency: string;
  readonly merchantOverride: boolean;
  readonly active: boolean;
}

export interface FxRateRequest {
  readonly baseCurrency: string;
  readonly targetCurrency: string;
  readonly rate: number;
  readonly provider?: string;
  readonly rateTimestamp?: string;
  readonly validFrom: string;
  readonly validTo?: string;
}

export interface AdminFxRate extends FxRateRequest {
  readonly id: string;
  readonly status: string;
  readonly version: number;
}

export interface RoundingRuleRequest {
  readonly code: string;
  readonly currency?: string;
  readonly marketId?: string;
  readonly strategy: 'NORMAL_DECIMAL' | 'WHOLE_NUMBER' | 'END_99' | 'END_95' | 'CUSTOM';
  readonly roundingMode: string;
  readonly decimalPlaces: number;
  readonly endingValue?: number;
  readonly priority: number;
}

export interface AdminRoundingRule extends RoundingRuleRequest {
  readonly id: string;
  readonly status: string;
  readonly version: number;
}

export interface FxGenerationRequest {
  readonly sourcePriceEntryId: string;
  readonly targetPriceListId: string;
  readonly at?: string;
  readonly replaceExistingFxDerived: boolean;
}

export interface FxGenerationPreview {
  readonly sourcePriceEntryId: string;
  readonly targetPriceListId: string;
  readonly baseCurrency: string;
  readonly targetCurrency: string;
  readonly fxRateId: string;
  readonly fxRate: number;
  readonly sourcePrice: number;
  readonly rawConvertedPrice: number;
  readonly currencyRoundedPrice: number;
  readonly suggestedPrice: number;
  readonly roundingRule: string;
  readonly existingPrice: number | null;
  readonly existingSource: string | null;
  readonly protectedManualPrice: boolean;
}

/**
 * Mirrors `PriceMaintenanceService.VariantPriceRow` — one SKU's own price.
 *
 * <p>Distinct from a style price: a style price is what every variant falls back
 * to, a variant price overrides it for one SKU. Both are real and a product can
 * have either, both, or neither.
 */
export interface VariantPriceRow {
  readonly variantId: string;
  readonly sku: string;
  readonly id: string;
  readonly amount: number;
  readonly mrp: number | null;
  readonly currency: string;
  readonly marketId: string | null;
  readonly minQty: number;
  readonly active: boolean;
  readonly version: number;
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

  /** Every variant price on one product, in one call rather than one per SKU. */
  forProductVariants(productId: string): Promise<VariantPriceRow[]> {
    return firstValueFrom(
      this.http.get<VariantPriceRow[]>(`${this.base}/products/${productId}/variant-prices`));
  }

  createForVariant(variantId: string, request: PriceRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceRowId: string }>(`${this.base}/variants/${variantId}`,
      request)).then(r => r.priceRowId);
  }

  createForProduct(productId: string, request: PriceRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceRowId: string }>(`${this.base}/products/${productId}`,
      request)).then(r => r.priceRowId);
  }

  reprice(priceRowId: string, version: number, amount: number, mrp?: number): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${priceRowId}`,
      { version, amount, mrp }));
  }

  withdraw(priceRowId: string, version: number): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${priceRowId}/withdraw`, { version }));
  }

  exportCatalog(currency = 'INR'): Promise<CatalogPriceRow[]> {
    return firstValueFrom(this.http.get<CatalogPriceRow[]>(`${this.base}/export`, { params: { currency } }));
  }

  bulkImport(rows: readonly BulkPriceRow[], currency = 'INR', marketId?: string): Promise<BulkPriceResult[]> {
    const params: Record<string, string> = { currency };
    if (marketId) params['marketId'] = marketId;
    return firstValueFrom(this.http.post<BulkPriceResult[]>(`${this.base}/bulk-import`, rows,
      { params }));
  }

  priceLists(): Promise<AdminPriceList[]> {
    return firstValueFrom(this.http.get<AdminPriceList[]>('/admin/v1/price-lists'));
  }

  createPriceList(request: PriceListRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceListId: string }>('/admin/v1/price-lists', request))
      .then(result => result.priceListId);
  }

  setPriceListStatus(list: AdminPriceList, status: string): Promise<AdminPriceList> {
    return firstValueFrom(this.http.patch<AdminPriceList>(
      `/admin/v1/price-lists/${list.id}/status`, { version: list.version, status }));
  }

  entriesForPriceList(priceListId: string): Promise<AdminContextualPriceEntry[]> {
    return firstValueFrom(this.http.get<AdminContextualPriceEntry[]>(
      `${this.base}/price-lists/${priceListId}/entries`));
  }

  createContextualEntry(request: ContextualPriceEntryRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceEntryId: string }>(`${this.base}/entries`, request))
      .then(result => result.priceEntryId);
  }

  fxRates(): Promise<AdminFxRate[]> {
    return firstValueFrom(this.http.get<AdminFxRate[]>('/admin/v1/fx-rates'));
  }

  createFxRate(request: FxRateRequest): Promise<AdminFxRate> {
    return firstValueFrom(this.http.post<AdminFxRate>('/admin/v1/fx-rates', request));
  }

  setFxRateStatus(rate: AdminFxRate, status: string): Promise<AdminFxRate> {
    return firstValueFrom(this.http.patch<AdminFxRate>(
      `/admin/v1/fx-rates/${rate.id}/status`, { version: rate.version, status }));
  }

  roundingRules(): Promise<AdminRoundingRule[]> {
    return firstValueFrom(this.http.get<AdminRoundingRule[]>('/admin/v1/price-rounding-rules'));
  }

  createRoundingRule(request: RoundingRuleRequest): Promise<AdminRoundingRule> {
    return firstValueFrom(this.http.post<AdminRoundingRule>('/admin/v1/price-rounding-rules', request));
  }

  setRoundingRuleStatus(rule: AdminRoundingRule, status: string): Promise<AdminRoundingRule> {
    return firstValueFrom(this.http.patch<AdminRoundingRule>(
      `/admin/v1/price-rounding-rules/${rule.id}/status`, { version: rule.version, status }));
  }

  previewFxPrice(request: FxGenerationRequest): Promise<FxGenerationPreview> {
    return firstValueFrom(this.http.post<FxGenerationPreview>(
      '/admin/v1/prices/generate-market-prices/preview', request));
  }

  generateFxPrice(request: FxGenerationRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceEntryId: string }>(
      '/admin/v1/prices/generate-market-prices', request)).then(result => result.priceEntryId);
  }
}
