import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `DashboardService.Window`. */
export interface DashboardWindow {
  readonly orderCount: number;
  /** One figure per currency — never a total across them, which would not be an amount. */
  readonly revenue: readonly { readonly currency: string; readonly revenue: number }[];
}

/** Mirrors `DashboardService.DashboardSummary`. */
export interface DashboardSummary {
  readonly today: DashboardWindow;
  readonly last7Days: DashboardWindow;
  readonly ordersAwaitingFulfilment: number;
  readonly returnsAwaitingInspection: number;
  readonly lowStockAlerts: number;
  readonly abandonedCarts: number;
  readonly activePromotions: number;
  readonly activeCoupons: number;
}

@Injectable({ providedIn: 'root' })
export class DashboardAdminApi {

  private readonly http = inject(HttpClient);

  summary(): Promise<DashboardSummary> {
    return firstValueFrom(this.http.get<DashboardSummary>('/admin/v1/dashboard'));
  }
}
