import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MarketsAdminApi, MarketFields, MarketView } from './markets.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';
import { TabsComponent, TabItem } from '../shared/tabs/tabs';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';
import { AdminPublicationRow } from '../catalog/catalog.api';
import { AdminPage } from '../admin-page.model';

const TABS: readonly TabItem[] = [
  { id: 'general', label: 'General' },
  { id: 'countries', label: 'Countries' },
  { id: 'assortment', label: 'Assortment' },
];

const EMPTY: MarketFields = {
  name: '', defaultCountry: null, defaultCurrency: null, defaultLanguage: null, timezone: null,
};

/** Create when the route has no id; a tabbed Market Details page when it does. */
@Component({
  selector: 'app-market-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent, TabsComponent,
            DataGridComponent],
  templateUrl: './market-edit.page.html',
  styleUrl: './market-edit.page.scss',
})
export class MarketEditPageComponent {

  private readonly api = inject(MarketsAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  // --------------------------------------------------------------- assortment
  //
  // What this market sells. Only ever subtractive: withdrawing takes a product
  // out of one country, it never publishes one the store has not. A market
  // misconfiguration can therefore hide something that should have sold —
  // recoverable — but can never expose something unreleased.

  protected readonly assortmentPage = signal(0);
  protected readonly assortmentSize = 20;
  protected assortmentQuery = '';
  protected readonly assortmentResult = signal<AdminPage<AdminPublicationRow> | null>(null);
  protected readonly assortmentLoading = signal(false);

  protected readonly assortmentColumns: readonly DataGridColumn<AdminPublicationRow>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'visible', label: 'Sold here', cellClass: r => r.visible ? 'pill' : '',
      render: r => r.visible ? 'YES' : 'WITHDRAWN' },
  ];
  protected readonly assortmentRowKey = (row: AdminPublicationRow): string => row.productId;
  protected readonly assortmentBulkActions: readonly BulkAction<AdminPublicationRow>[] = [
    { label: 'Withdraw from market', run: rows => this.setAssortment(rows, false),
      disabled: rows => rows.every(r => !r.visible) },
    { label: 'Restore to market', run: rows => this.setAssortment(rows, true),
      disabled: rows => rows.every(r => r.visible) },
  ];

  protected async searchAssortment(): Promise<void> {
    this.assortmentPage.set(0);
    await this.loadAssortment();
  }

  protected async goToAssortmentPage(page: number): Promise<void> {
    this.assortmentPage.set(page);
    await this.loadAssortment();
  }

  private async loadAssortment(): Promise<void> {
    if (!this.marketId) return;
    this.assortmentLoading.set(true);
    try {
      this.assortmentResult.set(await this.api.assortment(this.marketId,
        this.assortmentPage(), this.assortmentSize, this.assortmentQuery.trim() || undefined));
    } finally {
      this.assortmentLoading.set(false);
    }
  }

  private async setAssortment(rows: readonly AdminPublicationRow[],
                              available: boolean): Promise<void> {
    if (!this.marketId) return;
    await Promise.all(rows.map(row => available
      ? this.api.restoreToMarket(this.marketId!, row.code)
      : this.api.withdrawFromMarket(this.marketId!, row.code)));
    this.notifications.success(available ? 'Restored to market.' : 'Withdrawn from market.');
    await this.loadAssortment();
  }

  protected readonly marketId = inject(ActivatedRoute).snapshot.paramMap.get('marketId');
  protected readonly isNew = this.marketId === null;

  protected readonly tabs = TABS;
  protected readonly activeTab = signal('general');

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly market = signal<MarketView | null>(null);

  protected code = '';
  protected form: MarketFields = { ...EMPTY };
  protected newCountry = '';
  protected newCountryIsDefault = false;

  constructor() {
    if (this.marketId) void this.load();
  }

  protected selectTab(id: string): void {
    this.activeTab.set(id);
    if (id === 'assortment' && this.assortmentResult() === null) void this.loadAssortment();
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.form.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      if (this.isNew) {
        const created = await this.api.create(this.code.trim(), this.normalised());
        this.notifications.success('Market created.');
        await this.router.navigate(['/markets', created.id]);
      } else {
        const current = this.market();
        await this.api.update(this.marketId!, this.normalised(), current?.rowVersion ?? 0);
        this.notifications.success('Market saved.');
        await this.load();
      }
    } catch (failure: unknown) {
      this.report(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async changeStatus(status: MarketView['status']): Promise<void> {
    if (status === 'ARCHIVED') {
      const confirmed = await this.confirmation.confirm({
        title: 'Archive this market?',
        message: 'Websites using this market will stop resolving it. Archived markets cannot be reopened.',
        confirmLabel: 'Archive',
        tone: 'danger',
      });
      if (!confirmed) return;
    }
    await this.run(() => this.api.changeStatus(this.marketId!, status), 'Market updated.');
  }

  // ------------------------------------------------------------- countries

  protected async addCountry(): Promise<void> {
    const code = this.newCountry.trim().toUpperCase();
    if (!code) return;
    await this.run(() => this.api.addCountry(this.marketId!, code, this.newCountryIsDefault),
      `${code} added.`);
    this.newCountry = '';
    this.newCountryIsDefault = false;
  }

  protected async setDefaultCountry(countryCode: string): Promise<void> {
    await this.run(() => this.api.setDefaultCountry(this.marketId!, countryCode),
      `${countryCode} is now the default.`);
  }

  protected async removeCountry(countryCode: string): Promise<void> {
    await this.run(() => this.api.removeCountry(this.marketId!, countryCode),
      `${countryCode} removed.`);
  }

  // ---------------------------------------------------------------- shared

  /** Blank fields mean "not set", which is different from an empty string. */
  private normalised(): MarketFields {
    const blankToNull = (value: string | null) =>
      value === null || value.trim() === '' ? null : value.trim();
    return {
      name: this.form.name.trim(),
      defaultCountry: blankToNull(this.form.defaultCountry)?.toUpperCase() ?? null,
      defaultCurrency: blankToNull(this.form.defaultCurrency)?.toUpperCase() ?? null,
      defaultLanguage: blankToNull(this.form.defaultLanguage),
      timezone: blankToNull(this.form.timezone),
    };
  }

  private async run(action: () => Promise<unknown>, success: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      await this.load();
      this.notifications.success(success);
    } catch (failure: unknown) {
      this.report(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    try {
      const market = await this.api.one(this.marketId!);
      this.market.set(market);
      this.code = market.code;
      this.form = {
        name: market.name, defaultCountry: market.defaultCountry,
        defaultCurrency: market.defaultCurrency, defaultLanguage: market.defaultLanguage,
        timezone: market.timezone,
      };
    } catch (failure: unknown) {
      this.report(failure);
    } finally {
      this.loading.set(false);
    }
  }

  private report(failure: unknown): void {
    const detail = (failure as { error?: { detail?: string } })?.error?.detail;
    this.error.set(detail ?? 'Something went wrong. Please try again.');
  }
}
