import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `PromotionAdminService.PromotionSummary`. */
export interface PromotionSummary {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly priority: number;
  readonly startAt: string | null;
  readonly endAt: string | null;
}

@Injectable({ providedIn: 'root' })
export class StorePromotionsAdminApi {

  private readonly http = inject(HttpClient);

  assigned(storeId: string): Promise<readonly PromotionSummary[]> {
    return firstValueFrom(this.http.get<readonly PromotionSummary[]>(`/admin/v1/stores/${storeId}/promotions`));
  }

  available(storeId: string): Promise<readonly PromotionSummary[]> {
    return firstValueFrom(this.http.get<readonly PromotionSummary[]>(
      `/admin/v1/stores/${storeId}/promotions/available`));
  }

  assign(storeId: string, code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/stores/${storeId}/promotions/${code}`, {}));
  }

  unassign(storeId: string, code: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/stores/${storeId}/promotions/${code}`));
  }
}
