import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `StoreWarehouseService.WarehouseRef` — every warehouse, for the assignment picker. */
export interface WarehouseRef {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly warehouseType: string;
  readonly active: boolean;
}

/** Mirrors `StoreWarehouseService.AssignmentView`. */
export interface StoreWarehouseAssignment {
  readonly storeId: string;
  readonly warehouseId: string;
  readonly warehouseCode: string;
  readonly warehouseName: string;
  readonly priority: number;
}

@Injectable({ providedIn: 'root' })
export class StoreWarehousesAdminApi {

  private readonly http = inject(HttpClient);

  available(storeId: string): Promise<readonly WarehouseRef[]> {
    return firstValueFrom(this.http.get<readonly WarehouseRef[]>(`/admin/v1/stores/${storeId}/warehouses/available`));
  }

  list(storeId: string): Promise<readonly StoreWarehouseAssignment[]> {
    return firstValueFrom(this.http.get<readonly StoreWarehouseAssignment[]>(`/admin/v1/stores/${storeId}/warehouses`));
  }

  assign(storeId: string, warehouseId: string): Promise<StoreWarehouseAssignment> {
    return firstValueFrom(this.http.post<StoreWarehouseAssignment>(
      `/admin/v1/stores/${storeId}/warehouses`, { warehouseId }));
  }

  unassign(storeId: string, warehouseId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/stores/${storeId}/warehouses/${warehouseId}`));
  }

  setPriority(storeId: string, warehouseId: string, priority: number): Promise<StoreWarehouseAssignment> {
    return firstValueFrom(this.http.patch<StoreWarehouseAssignment>(
      `/admin/v1/stores/${storeId}/warehouses/${warehouseId}/priority`, { priority }));
  }
}
