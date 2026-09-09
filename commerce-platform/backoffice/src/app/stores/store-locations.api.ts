import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `StoreLocationService.LocationView` — address/geo/contact, distinct from a warehouse. */
export interface LocationView {
  readonly id: string;
  readonly storeId: string;
  readonly code: string;
  readonly name: string;
  readonly addressLine1: string;
  readonly addressLine2: string | null;
  readonly city: string;
  readonly region: string | null;
  readonly postalCode: string | null;
  readonly country: string;
  readonly contactName: string | null;
  readonly contactEmail: string | null;
  readonly contactPhone: string | null;
  readonly latitude: number | null;
  readonly longitude: number | null;
  readonly timezone: string;
  readonly locationType: string;
  readonly active: boolean;
  readonly primary: boolean;
}

export interface LocationFields {
  readonly code: string;
  readonly name: string;
  readonly addressLine1: string;
  readonly addressLine2: string | null;
  readonly city: string;
  readonly region: string | null;
  readonly postalCode: string | null;
  readonly country: string;
  readonly contactName: string | null;
  readonly contactEmail: string | null;
  readonly contactPhone: string | null;
  readonly latitude: number | null;
  readonly longitude: number | null;
  readonly timezone: string | null;
  readonly locationType: string | null;
}

@Injectable({ providedIn: 'root' })
export class StoreLocationsAdminApi {

  private readonly http = inject(HttpClient);

  list(storeId: string): Promise<readonly LocationView[]> {
    return firstValueFrom(this.http.get<readonly LocationView[]>(`/admin/v1/stores/${storeId}/locations`));
  }

  create(storeId: string, fields: LocationFields): Promise<LocationView> {
    return firstValueFrom(this.http.post<LocationView>(`/admin/v1/stores/${storeId}/locations`, fields));
  }

  update(storeId: string, locationId: string, fields: LocationFields): Promise<LocationView> {
    return firstValueFrom(this.http.put<LocationView>(
      `/admin/v1/stores/${storeId}/locations/${locationId}`, fields));
  }

  delete(storeId: string, locationId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/stores/${storeId}/locations/${locationId}`));
  }

  setPrimary(storeId: string, locationId: string): Promise<LocationView> {
    return firstValueFrom(this.http.patch<LocationView>(
      `/admin/v1/stores/${storeId}/locations/${locationId}/primary`, {}));
  }
}
