import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPublicationRow } from '../catalog/catalog.api';
import { AdminPage } from '../admin-page.model';

export type MarketStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';

/** Mirrors `MarketAdminService.CountryView`. */
export interface CountryView {
  readonly countryCode: string;
  readonly isDefault: boolean;
}

/** Mirrors `MarketAdminService.MarketView` — reusable geography, not one site's settings. */
export interface MarketView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: MarketStatus;
  readonly defaultCountry: string | null;
  readonly defaultCurrency: string | null;
  readonly defaultLanguage: string | null;
  readonly timezone: string | null;
  readonly countries: readonly CountryView[];
  readonly rowVersion: number;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface MarketFields {
  readonly name: string;
  readonly defaultCountry: string | null;
  readonly defaultCurrency: string | null;
  readonly defaultLanguage: string | null;
  readonly timezone: string | null;
}

@Injectable({ providedIn: 'root' })
export class MarketsAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/markets';

  list(): Promise<readonly MarketView[]> {
    return firstValueFrom(this.http.get<readonly MarketView[]>(this.base));
  }

  one(marketId: string): Promise<MarketView> {
    return firstValueFrom(this.http.get<MarketView>(`${this.base}/${marketId}`));
  }

  create(code: string, fields: MarketFields): Promise<MarketView> {
    return firstValueFrom(this.http.post<MarketView>(this.base,
      { code, ...fields, expectedVersion: 0 }));
  }

  update(marketId: string, fields: MarketFields, expectedVersion: number): Promise<MarketView> {
    return firstValueFrom(this.http.put<MarketView>(`${this.base}/${marketId}`,
      { code: '', ...fields, expectedVersion }));
  }

  changeStatus(marketId: string, status: MarketStatus): Promise<MarketView> {
    return firstValueFrom(this.http.patch<MarketView>(`${this.base}/${marketId}/status`, { status }));
  }

  // ------------------------------------------------------------- countries

  addCountry(marketId: string, countryCode: string, isDefault: boolean): Promise<MarketView> {
    return firstValueFrom(this.http.post<MarketView>(`${this.base}/${marketId}/countries`,
      { countryCode, isDefault }));
  }

  setDefaultCountry(marketId: string, countryCode: string): Promise<MarketView> {
    return firstValueFrom(this.http.patch<MarketView>(
      `${this.base}/${marketId}/countries/${countryCode}/default`, {}));
  }

  removeCountry(marketId: string, countryCode: string): Promise<MarketView> {
    return firstValueFrom(this.http.delete<MarketView>(
      `${this.base}/${marketId}/countries/${countryCode}`));
  }

  /**
   * What this market sells — every product, with whether it is still available
   * here.
   *
   * <p>Reads the opposite way round from store and website publishing: a
   * product is in a market's assortment unless something withdrew it, so most
   * rows come back available with no row behind them at all.
   */
  assortment(marketId: string, page: number, size: number,
             q?: string): Promise<AdminPage<AdminPublicationRow>> {
    const params: Record<string, string | number> = q ? { page, size, q } : { page, size };
    return firstValueFrom(this.http.get<AdminPage<AdminPublicationRow>>(
      `/admin/v1/markets/${marketId}/products`, { params }));
  }

  /** Takes a product out of this market. Never removes it from the store. */
  withdrawFromMarket(marketId: string, code: string): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`/admin/v1/markets/${marketId}/products/${code}/withdraw`, {}));
  }

  restoreToMarket(marketId: string, code: string): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`/admin/v1/markets/${marketId}/products/${code}/restore`, {}));
  }
}