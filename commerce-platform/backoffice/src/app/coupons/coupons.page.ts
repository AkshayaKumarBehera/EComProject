import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CouponsAdminApi, CouponView } from './coupons.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

@Component({
  selector: 'app-coupons-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './coupons.page.html',
  styleUrl: './coupons.page.scss',
})
export class CouponsAdminPageComponent {

  private readonly api = inject(CouponsAdminApi);
  private readonly router = inject(Router);

  protected readonly coupons = signal<readonly CouponView[]>([]);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<CouponView>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'promotionCodes', label: 'Promotions', render: c => c.promotionCodes.join(', ') || '—' },
    { key: 'redemptionCount', label: 'Redeemed' },
    { key: 'active', label: 'Status', cellClass: () => 'pill', render: c => c.active ? 'ACTIVE' : 'INACTIVE' },
  ];

  protected readonly rowKey = (coupon: CouponView): string => coupon.code;

  constructor() {
    void this.load();
  }

  protected open(coupon: CouponView): void {
    void this.router.navigate(['/coupons', coupon.code]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.coupons.set(await this.api.list());
    this.loading.set(false);
  }
}
