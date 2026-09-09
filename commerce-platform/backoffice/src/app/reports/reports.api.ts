import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface DailySales {
  readonly date: string;
  readonly orderCount: number;
  readonly revenue: number;
}

export interface SalesReport {
  readonly days: readonly DailySales[];
  readonly totalOrders: number;
  readonly totalRevenue: number;
}

export interface BestSeller {
  readonly sku: string;
  readonly productName: string;
  readonly quantitySold: number;
  readonly revenue: number;
}

export interface CouponRedemptionRow {
  readonly couponCode: string;
  readonly promotionCode: string | null;
  readonly redemptions: number;
}

@Injectable({ providedIn: 'root' })
export class ReportsAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/reports';

  sales(from: string, to: string): Promise<SalesReport> {
    return firstValueFrom(this.http.get<SalesReport>(`${this.base}/sales`, { params: { from, to } }));
  }

  bestSellers(from: string, to: string, limit = 20): Promise<readonly BestSeller[]> {
    return firstValueFrom(this.http.get<readonly BestSeller[]>(`${this.base}/best-sellers`,
      { params: { from, to, limit } }));
  }

  couponRedemptions(from: string, to: string): Promise<readonly CouponRedemptionRow[]> {
    return firstValueFrom(this.http.get<readonly CouponRedemptionRow[]>(`${this.base}/coupon-redemptions`,
      { params: { from, to } }));
  }
}
