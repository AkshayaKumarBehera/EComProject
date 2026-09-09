import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/**
 * Mirrors `PromotionRules`'s four evaluable shapes — the only ones this admin
 * form can author. A null field means that piece of the mechanic is unused,
 * not zero: a `percentOff` of `null` is "no percentage action", not "0% off".
 */
export interface Mechanic {
  readonly minOrderValue: number | null;
  readonly percentOff: number | null;
  readonly percentOffCap: number | null;
  readonly amountOff: number | null;
  readonly freeDelivery: boolean;
}

export interface PromotionSummary {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly priority: number;
  readonly startAt: string | null;
  readonly endAt: string | null;
}

export interface PromotionDetailView extends PromotionSummary {
  readonly description: string | null;
  readonly firedMessage: string | null;
  readonly potentialMessage: string | null;
  readonly excludeFromDisplay: boolean;
  readonly storeIds: readonly string[];
  readonly mechanic: Mechanic;
}

export interface PromotionDetails {
  readonly name: string;
  readonly description: string | null;
  readonly firedMessage: string | null;
  readonly potentialMessage: string | null;
  readonly priority: number;
  readonly startAt: string | null;
  readonly endAt: string | null;
  readonly excludeFromDisplay: boolean;
  readonly storeIds: readonly string[];
  readonly mechanic: Mechanic;
}

@Injectable({ providedIn: 'root' })
export class PromotionsAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/promotions';

  list(): Promise<readonly PromotionSummary[]> {
    return firstValueFrom(this.http.get<readonly PromotionSummary[]>(this.base));
  }

  one(code: string): Promise<PromotionDetailView> {
    return firstValueFrom(this.http.get<PromotionDetailView>(`${this.base}/${code}`));
  }

  create(code: string, details: PromotionDetails): Promise<PromotionSummary> {
    return firstValueFrom(this.http.post<PromotionSummary>(this.base, { code, details }));
  }

  update(code: string, details: PromotionDetails): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${code}`, details));
  }

  publish(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/publish`, {}));
  }

  deactivate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/deactivate`, {}));
  }

  archive(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/archive`, {}));
  }
}
