import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { formatMoney } from '../shared/money';
import { RouterLink } from '@angular/router';
import { DashboardAdminApi, DashboardSummary } from './dashboard.api';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

interface Tile {
  readonly label: string;
  readonly value: string;
  readonly link: string;
  readonly tone: 'default' | 'warn';
}

/**
 * The one screen that says where to look first, rather than a worklist you
 * already have to know exists. Every tile links to the real screen behind it —
 * a number with nowhere to go is a trivia fact, not an operational tool.
 */
@Component({
  selector: 'app-dashboard-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, LoadingIndicatorComponent],
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.scss',
})
export class DashboardAdminPageComponent {

  private readonly api = inject(DashboardAdminApi);

  protected readonly summary = signal<DashboardSummary | null>(null);
  protected readonly loading = signal(true);

  constructor() {
    void this.load();
  }

  protected tiles(): readonly Tile[] {
    const s = this.summary();
    if (!s) return [];
    return [
      { label: "Today's orders", value: `${s.today.orderCount} · ${this.revenue(s.today.revenue)}`,
        link: '/orders', tone: 'default' },
      { label: 'Last 7 days', value: `${s.last7Days.orderCount} · ${this.revenue(s.last7Days.revenue)}`,
        link: '/orders', tone: 'default' },
      { label: 'Awaiting fulfilment', value: String(s.ordersAwaitingFulfilment),
        link: '/orders', tone: s.ordersAwaitingFulfilment > 0 ? 'warn' : 'default' },
      { label: 'Returns awaiting inspection', value: String(s.returnsAwaitingInspection),
        link: '/returns', tone: s.returnsAwaitingInspection > 0 ? 'warn' : 'default' },
      { label: 'Low stock alerts', value: String(s.lowStockAlerts),
        link: '/stock', tone: s.lowStockAlerts > 0 ? 'warn' : 'default' },
      { label: 'Abandoned carts (24h)', value: String(s.abandonedCarts),
        link: '/carts', tone: 'default' },
      { label: 'Active promotions', value: String(s.activePromotions),
        link: '/promotions', tone: 'default' },
      { label: 'Active coupons', value: String(s.activeCoupons),
        link: '/coupons', tone: 'default' },
    ];
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.summary.set(await this.api.summary());
    this.loading.set(false);
  }

  /**
   * Revenue, one figure per currency.
   *
   * <p>Not a total. Adding ₹2,999 to $35.99 gives a number that is not an amount
   * of anything, and whichever symbol went in front of it would state a price
   * nobody was charged. A single reporting figure needs a reporting currency and
   * a decision about which rate to convert at; neither exists yet, so the tile
   * shows what was actually taken.
   */
  private revenue(lines: readonly { currency: string; revenue: number }[]): string {
    if (!lines.length) return formatMoney(0, null);
    return lines.map(l => formatMoney(l.revenue, l.currency)).join(' + ');
  }
}
