import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `WarehouseAdminService.WarehouseView` — a fulfilment location, never a sales channel. */
export interface WarehouseView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly displayName: string | null;
  readonly warehouseType: string;
  readonly pickupEnabled: boolean;
  readonly shipsOrders: boolean;
  readonly line1: string | null;
  readonly line2: string | null;
  readonly city: string | null;
  readonly state: string | null;
  readonly stateCode: string | null;
  readonly postalCode: string | null;
  readonly country: string;
  readonly phone: string | null;
  readonly sourcingEnabled: boolean;
  readonly sourcingPriority: number;
  readonly active: boolean;
}

/** Mirrors `WarehouseAdminService.WarehouseDetails` — every field a create/edit form owns, besides code and type. */
export interface WarehouseDetails {
  readonly name: string;
  readonly displayName: string | null;
  readonly line1: string | null;
  readonly line2: string | null;
  readonly city: string | null;
  readonly state: string | null;
  readonly stateCode: string | null;
  readonly postalCode: string | null;
  readonly country: string;
  readonly phone: string | null;
  readonly pickupEnabled: boolean;
  readonly shipsOrders: boolean;
  readonly sourcingEnabled: boolean;
  readonly sourcingPriority: number;
}

export const WAREHOUSE_TYPES = ['DISTRIBUTION_CENTER', 'RETAIL_STORE', 'DARK_STORE', 'PARTNER_3PL'] as const;

@Injectable({ providedIn: 'root' })
export class WarehousesAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/warehouses';

  list(): Promise<readonly WarehouseView[]> {
    return firstValueFrom(this.http.get<readonly WarehouseView[]>(this.base));
  }

  one(code: string): Promise<WarehouseView> {
    return firstValueFrom(this.http.get<WarehouseView>(`${this.base}/${code}`));
  }

  create(code: string, warehouseType: string, details: WarehouseDetails): Promise<WarehouseView> {
    return firstValueFrom(this.http.post<WarehouseView>(this.base, { code, warehouseType, ...details }));
  }

  update(code: string, details: WarehouseDetails): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${code}`, details));
  }

  activate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/activate`, {}));
  }

  deactivate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/deactivate`, {}));
  }
}
