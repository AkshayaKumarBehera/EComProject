import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `StoreAdminService.StoreView` — a sales channel/storefront brand, never a physical location. */
export interface StoreView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly defaultLocale: string;
  readonly defaultCurrency: string;
  readonly country: string;
  readonly timezone: string;
  readonly returnWindowDays: number;
  readonly active: boolean;
  readonly rowVersion: number;
}

@Injectable({ providedIn: 'root' })
export class StoresAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/stores';

  list(): Promise<readonly StoreView[]> {
    return firstValueFrom(this.http.get<readonly StoreView[]>(this.base));
  }

  one(code: string): Promise<StoreView> {
    return firstValueFrom(this.http.get<StoreView>(`${this.base}/${code}`));
  }

  create(code: string, name: string, defaultLocale: string, defaultCurrency: string,
         country: string, timezone: string, returnWindowDays: number): Promise<StoreView> {
    return firstValueFrom(this.http.post<StoreView>(this.base,
      { code, name, defaultLocale, defaultCurrency, country, timezone, returnWindowDays }));
  }

  update(code: string, name: string, country: string, timezone: string,
         returnWindowDays: number, expectedVersion: number): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${code}`,
      { name, country, timezone, returnWindowDays, expectedVersion }));
  }

  activate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/activate`, {}));
  }

  deactivate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/deactivate`, {}));
  }
}
