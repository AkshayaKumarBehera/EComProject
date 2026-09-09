import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TaxAdminApi, TaxClassView, TaxRateView } from './tax.api';
import { NotificationService } from '../core/notification.service';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

/** GST slabs and their rate schedules — a master-detail page, since both lists are typically small. */
@Component({
  selector: 'app-tax-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DataGridComponent, LoadingIndicatorComponent],
  templateUrl: './tax.page.html',
  styleUrl: './tax.page.scss',
})
export class TaxAdminPageComponent {

  private readonly api = inject(TaxAdminApi);
  private readonly notifications = inject(NotificationService);

  protected readonly classes = signal<readonly TaxClassView[]>([]);
  protected readonly loading = signal(true);
  protected readonly selected = signal<TaxClassView | null>(null);
  protected readonly rates = signal<readonly TaxRateView[]>([]);
  protected readonly ratesLoading = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly classColumns: readonly DataGridColumn<TaxClassView>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'hsnCode', label: 'HSN', render: c => c.hsnCode ?? '—' },
  ];
  protected readonly classRowKey = (c: TaxClassView): string => c.id;

  protected readonly rateColumns: readonly DataGridColumn<TaxRateView>[] = [
    { key: 'country', label: 'Country' },
    { key: 'region', label: 'Region', render: r => r.region ?? 'All' },
    { key: 'rate', label: 'Rate', align: 'end', render: r => `${(r.rate * 100).toFixed(2)}%` },
    { key: 'minItemValue', label: 'Above', align: 'end', render: r => `₹${r.minItemValue}` },
    { key: 'validFrom', label: 'From', render: r => new Date(r.validFrom).toLocaleDateString('en-IN') },
    { key: 'validTo', label: 'To', render: r => r.validTo ? new Date(r.validTo).toLocaleDateString('en-IN') : 'open' },
  ];
  protected readonly rateRowKey = (r: TaxRateView): string => r.id;

  protected newClassCode = '';
  protected newClassName = '';
  protected newClassHsn = '';

  protected newRateCountry = 'IN';
  protected newRateRegion = '';
  protected newRatePercent: number | null = null;
  protected newRateMinValue = 0;
  protected newRateValidFrom = new Date().toISOString().slice(0, 10);
  protected newRateValidTo = '';

  constructor() {
    void this.loadClasses();
  }

  protected async select(taxClass: TaxClassView): Promise<void> {
    this.selected.set(taxClass);
    this.ratesLoading.set(true);
    this.rates.set(await this.api.ratesFor(taxClass.code));
    this.ratesLoading.set(false);
  }

  protected async createClass(): Promise<void> {
    if (!this.newClassCode.trim() || !this.newClassName.trim() || this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.api.createClass(this.newClassCode.trim(), this.newClassName.trim(),
        this.newClassHsn.trim() || null);
      this.newClassCode = '';
      this.newClassName = '';
      this.newClassHsn = '';
      this.notifications.success('Tax class created.');
      await this.loadClasses();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async addRate(): Promise<void> {
    const selected = this.selected();
    if (!selected || this.newRatePercent === null || this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.api.addRate(selected.code, this.newRateCountry.trim(),
        this.newRateRegion.trim() || null, this.newRatePercent / 100, this.newRateMinValue,
        new Date(this.newRateValidFrom).toISOString(),
        this.newRateValidTo ? new Date(this.newRateValidTo).toISOString() : null);
      this.newRatePercent = null;
      this.newRateMinValue = 0;
      this.newRateValidTo = '';
      this.notifications.success('Rate added.');
      this.rates.set(await this.api.ratesFor(selected.code));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadClasses(): Promise<void> {
    this.loading.set(true);
    this.classes.set(await this.api.listClasses());
    this.loading.set(false);
  }

  private reportFailure(failure: unknown): void {
    const problem = failure as { error?: { detail?: string } };
    const message = problem?.error?.detail ?? 'That action failed.';
    this.error.set(message);
    this.notifications.error(message);
  }
}
