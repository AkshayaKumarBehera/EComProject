import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/**
 * Mirrors `CouponAdminService.CouponView`. Only `SINGLE_CODE` can be created
 * here — the code the admin types in IS the redeemable code. `MULTI_CODE`
 * (a batch of distinct, signature-verified codes) is a separate, not-yet-built
 * follow-up; a coupon fetched from the API could in principle carry that type,
 * so the field is read but never offered on create.
 */
export interface CouponView {
  readonly code: string;
  readonly name: string;
  readonly couponType: string;
  readonly active: boolean;
  readonly startAt: string | null;
  readonly endAt: string | null;
  readonly maxTotalRedemptions: number | null;
  readonly maxRedemptionsPerCustomer: number | null;
  readonly promotionCodes: readonly string[];
  readonly redemptionCount: number;
}

export interface CouponDetails {
  readonly name: string;
  readonly active: boolean;
  readonly startAt: string | null;
  readonly endAt: string | null;
  readonly maxTotalRedemptions: number | null;
  readonly maxRedemptionsPerCustomer: number | null;
  readonly promotionCodes: readonly string[];
}

@Injectable({ providedIn: 'root' })
export class CouponsAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/coupons';

  list(): Promise<readonly CouponView[]> {
    return firstValueFrom(this.http.get<readonly CouponView[]>(this.base));
  }

  one(code: string): Promise<CouponView> {
    return firstValueFrom(this.http.get<CouponView>(`${this.base}/${code}`));
  }

  create(code: string, details: CouponDetails): Promise<CouponView> {
    return firstValueFrom(this.http.post<CouponView>(this.base, { code, details }));
  }

  update(code: string, details: CouponDetails): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${code}`, details));
  }

  activate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/activate`, {}));
  }

  deactivate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/deactivate`, {}));
  }
}
