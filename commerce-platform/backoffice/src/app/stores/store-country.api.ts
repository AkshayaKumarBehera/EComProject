import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `StoreDeliveryAdminService.StoreCountry`. */
export interface StoreCountry {
  readonly country: string;
  /** The currency checkout prices in for this country — its market's. */
  readonly currency: string;
  readonly marketCode: string | null;
}

export interface Rung {
  readonly minOrderValue: number;
  readonly cost: number;
}

/** Mirrors `StoreDeliveryAdminService.CountryMethod`. */
export interface CountryMethod {
  readonly modeCode: string;
  readonly name: string;
  readonly leadTimeDays: number;
  /** What this country says: INHERIT, OFFERED or NOT_OFFERED. */
  readonly availability: 'INHERIT' | 'OFFERED' | 'NOT_OFFERED';
  /** What checkout will actually do, after inheritance. */
  readonly offered: boolean;
  /** COUNTRY = its own tiers, STORE = store-wide tiers, NONE = cannot be priced here. */
  readonly ratesSource: 'COUNTRY' | 'STORE' | 'NONE';
  readonly currency: string;
  readonly rungs: readonly Rung[];
}

/** Mirrors `StoreTaxAdminService.RateView`. */
export interface TaxRateView {
  readonly id: string;
  readonly region: string | null;
  /** 18 for 18%. */
  readonly ratePercent: number;
  readonly minItemValue: number | null;
  readonly storeOwned: boolean;
}

/** A state, province or emirate from the platform's region list. */
export interface CountryRegion {
  readonly code: string;
  readonly name: string;
}

/** Mirrors `StoreTaxAdminService.ClassRates`. */
export interface ClassRates {
  readonly taxClassCode: string;
  readonly taxClassName: string;
  /** STORE = this store's rates apply, PLATFORM = the platform's, NONE = taxed at 0. */
  readonly source: 'STORE' | 'PLATFORM' | 'NONE';
  readonly effective: readonly TaxRateView[];
  readonly platformRates: readonly TaxRateView[];
}

/** Shipping methods and tax, configured per country of one Base Store. */
@Injectable({ providedIn: 'root' })
export class StoreCountryApi {

  private readonly http = inject(HttpClient);
  private base(storeId: string): string { return `/admin/v1/stores/${storeId}/countries`; }

  countries(storeId: string): Promise<readonly StoreCountry[]> {
    return firstValueFrom(this.http.get<readonly StoreCountry[]>(this.base(storeId)));
  }

  delivery(storeId: string, country: string, currency: string): Promise<readonly CountryMethod[]> {
    return firstValueFrom(this.http.get<readonly CountryMethod[]>(
      `${this.base(storeId)}/${country}/delivery`, { params: { currency } }));
  }

  /** @param offered null returns the country to the store-wide setting. */
  setAvailability(storeId: string, country: string, modeCode: string,
                  offered: boolean | null): Promise<void> {
    return firstValueFrom(this.http.put<void>(
      `${this.base(storeId)}/${country}/delivery/${modeCode}/availability`, { offered }));
  }

  /** The whole tier list. An empty list returns the country to the store-wide tiers. */
  replaceRates(storeId: string, country: string, modeCode: string, currency: string,
               rungs: readonly Rung[]): Promise<void> {
    return firstValueFrom(this.http.put<void>(
      `${this.base(storeId)}/${country}/delivery/${modeCode}/rates`, { currency, rungs }));
  }

  /** The regions a regional rate can name in this country; empty when it has none. */
  regions(storeId: string, country: string): Promise<readonly CountryRegion[]> {
    return firstValueFrom(
      this.http.get<readonly CountryRegion[]>(`${this.base(storeId)}/${country}/regions`));
  }

  tax(storeId: string, country: string): Promise<readonly ClassRates[]> {
    return firstValueFrom(this.http.get<readonly ClassRates[]>(`${this.base(storeId)}/${country}/tax`));
  }

  /** @param ratePercent 18 for 18% — the server stores the fraction. */
  addTaxRate(storeId: string, country: string, taxClassCode: string, ratePercent: number,
             region: string | null, minItemValue: number | null): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base(storeId)}/${country}/tax/rates`,
      { taxClassCode, ratePercent, region, minItemValue }));
  }

  removeTaxRate(storeId: string, country: string, rateId: string): Promise<void> {
    return firstValueFrom(this.http.request<void>('DELETE',
      `${this.base(storeId)}/${country}/tax/rates/${rateId}`));
  }
}
