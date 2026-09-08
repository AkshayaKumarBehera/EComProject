import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { PromotionsAdminApi, PromotionSummary } from './promotions.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

@Component({
  selector: 'app-promotions-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './promotions.page.html',
  styleUrl: './promotions.page.scss',
})
export class PromotionsAdminPageComponent {

  private readonly api = inject(PromotionsAdminApi);
  private readonly router = inject(Router);

  protected readonly promotions = signal<readonly PromotionSummary[]>([]);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<PromotionSummary>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'priority', label: 'Priority' },
    { key: 'endAt', label: 'Ends', render: p => p.endAt ? new Date(p.endAt).toLocaleDateString() : '—' },
  ];

  protected readonly rowKey = (promotion: PromotionSummary): string => promotion.id;

  constructor() {
    void this.load();
  }

  protected open(promotion: PromotionSummary): void {
    void this.router.navigate(['/promotions', promotion.code]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.promotions.set(await this.api.list());
    this.loading.set(false);
  }
}
