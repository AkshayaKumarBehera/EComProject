import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MarketsAdminApi, MarketView } from './markets.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

/**
 * Reusable Market definitions.
 *
 * <p>Deliberately separate from the Store tree: a Market is shared geography,
 * and editing one changes every website that uses it. Nesting it under a single
 * store would suggest otherwise.
 */
@Component({
  selector: 'app-markets-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './markets.page.html',
  styleUrl: './markets.page.scss',
})
export class MarketsPageComponent {

  private readonly api = inject(MarketsAdminApi);
  private readonly router = inject(Router);

  protected readonly markets = signal<readonly MarketView[]>([]);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<MarketView>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    // Countries, not country: a market may cover several, and showing one would
    // teach operators the wrong model.
    { key: 'countries', label: 'Countries',
      render: m => m.countries.length === 0
        ? '—'
        : m.countries.map(c => c.isDefault ? `${c.countryCode}*` : c.countryCode).join(', ') },
    { key: 'defaultCurrency', label: 'Currency', render: m => m.defaultCurrency ?? '—' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'updatedAt', label: 'Updated',
      render: m => new Date(m.updatedAt).toLocaleDateString('en-IN') },
  ];

  protected readonly rowKey = (market: MarketView): string => market.id;

  constructor() {
    void this.load();
  }

  protected open(market: MarketView): void {
    void this.router.navigate(['/markets', market.id]);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    try {
      this.markets.set(await this.api.list());
    } finally {
      this.loading.set(false);
    }
  }
}
