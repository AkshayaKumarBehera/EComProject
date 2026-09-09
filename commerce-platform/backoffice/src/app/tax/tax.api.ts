import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `TaxAdminService.TaxClassView` — a GST slab grouping. */
export interface TaxClassView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly hsnCode: string | null;
}

/** Mirrors `TaxAdminService.TaxRateView` — one rate in a class's schedule. Rates are append-only. */
export interface TaxRateView {
  readonly id: string;
  readonly taxClassId: string;
  readonly country: string;
  readonly region: string | null;
  readonly rate: number;
  readonly minItemValue: number;
  readonly validFrom: string;
  readonly validTo: string | null;
}

@Injectable({ providedIn: 'root' })
export class TaxAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/tax';

  listClasses(): Promise<readonly TaxClassView[]> {
    return firstValueFrom(this.http.get<readonly TaxClassView[]>(`${this.base}/classes`));
  }

  createClass(code: string, name: string, hsnCode: string | null): Promise<TaxClassView> {
    return firstValueFrom(this.http.post<TaxClassView>(`${this.base}/classes`, { code, name, hsnCode }));
  }

  renameClass(code: string, name: string, hsnCode: string | null): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/classes/${code}`, { name, hsnCode }));
  }

  ratesFor(code: string): Promise<readonly TaxRateView[]> {
    return firstValueFrom(this.http.get<readonly TaxRateView[]>(`${this.base}/classes/${code}/rates`));
  }

  addRate(code: string, country: string, region: string | null, rate: number, minItemValue: number,
          validFrom: string, validTo: string | null): Promise<TaxRateView> {
    return firstValueFrom(this.http.post<TaxRateView>(`${this.base}/classes/${code}/rates`,
      { country, region, rate, minItemValue, validFrom, validTo }));
  }
}
