import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `StoreLocationService.LocationView`, the public read fields only. */
export interface StoreLocationView {
  readonly id: string;
  readonly name: string;
  readonly addressLine1: string;
  readonly addressLine2: string | null;
  readonly city: string;
  readonly region: string | null;
  readonly postalCode: string | null;
  readonly country: string;
  readonly contactPhone: string | null;
}

@Injectable({ providedIn: 'root' })
export class StoreLocatorApi {

  private readonly http = inject(HttpClient);

  list(country?: string): Promise<readonly StoreLocationView[]> {
    return firstValueFrom(this.http.get<readonly StoreLocationView[]>('/storefront/v1/store-locations',
      { params: country ? { country } : {} }));
  }
}
