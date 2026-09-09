import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReportsAdminApi, SalesReport, BestSeller, CouponRedemptionRow } from './reports.api';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { toCsv, downloadText } from '../shared/csv';

/** Three read-only reports over data the platform already writes elsewhere — no charting library, no new tables. */
@Component({
  selector: 'app-reports-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LoadingIndicatorComponent],
  templateUrl: './reports.page.html',
  styleUrl: './reports.page.scss',
})
export class ReportsAdminPageComponent {

  private readonly api = inject(ReportsAdminApi);

  protected from: string;
  protected to: string;
  protected readonly loading = signal(true);
  protected readonly sales = signal<SalesReport | null>(null);
  protected readonly bestSellers = signal<readonly BestSeller[]>([]);
  protected readonly redemptions = signal<readonly CouponRedemptionRow[]>([]);

  constructor() {
    const today = new Date();
    const weekAgo = new Date(today);
    weekAgo.setDate(today.getDate() - 6);
    this.to = today.toISOString().slice(0, 10);
    this.from = weekAgo.toISOString().slice(0, 10);
    void this.run();
  }

  protected maxRevenue(): number {
    return Math.max(1, ...this.sales()?.days.map(d => d.revenue) ?? [1]);
  }

  protected money(amount: number): string {
    return Math.round(amount).toLocaleString('en-IN');
  }

  protected async run(): Promise<void> {
    if (!this.from || !this.to) return;
    this.loading.set(true);
    const [sales, bestSellers, redemptions] = await Promise.all([
      this.api.sales(this.from, this.to),
      this.api.bestSellers(this.from, this.to),
      this.api.couponRedemptions(this.from, this.to),
    ]);
    this.sales.set(sales);
    this.bestSellers.set(bestSellers);
    this.redemptions.set(redemptions);
    this.loading.set(false);
  }

  protected exportSales(): void {
    const report = this.sales();
    if (!report) return;
    downloadText(`sales-${this.from}-to-${this.to}.csv`,
      toCsv(['date', 'orderCount', 'revenue'], report.days));
  }

  protected exportBestSellers(): void {
    downloadText(`best-sellers-${this.from}-to-${this.to}.csv`,
      toCsv(['sku', 'productName', 'quantitySold', 'revenue'], this.bestSellers()));
  }

  protected exportRedemptions(): void {
    downloadText(`coupon-redemptions-${this.from}-to-${this.to}.csv`,
      toCsv(['couponCode', 'promotionCode', 'redemptions'], this.redemptions()));
  }
}
