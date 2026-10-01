import { Component, ChangeDetectionStrategy, inject, input, signal, computed, effect } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StoreCountryApi, StoreCountry, ClassRates, TaxRateView } from './store-country.api';
import { NotificationService } from '../core/notification.service';
import { ConfirmationService } from '../core/confirmation.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

/**
 * Tax rates for one country of a Base Store.
 *
 * <p>Platform rates apply unless the store sets its own for a tax class in a
 * country — and then the store's replace the platform's there entirely. The
 * platform's are always shown, struck through when overridden, so an operator
 * can see exactly what they are replacing.
 *
 * <p>Rates are entered as percentages. A class with no rate anywhere is taxed
 * at 0 in that country, and the screen says so rather than leaving a blank.
 */
@Component({
  selector: 'app-store-tax-countries',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LoadingIndicatorComponent],
  templateUrl: './store-tax-countries.html',
  styleUrl: './store-country.scss',
})
export class StoreTaxCountriesComponent {
  readonly storeId = input.required<string>();

  private readonly api = inject(StoreCountryApi);
  private readonly notifications = inject(NotificationService);
  private readonly confirmation = inject(ConfirmationService);

  protected readonly countries = signal<readonly StoreCountry[]>([]);
  protected readonly selected = signal<string>('');
  protected readonly classes = signal<readonly ClassRates[]>([]);
  protected readonly loading = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected newClass = '';
  protected newRate = '';
  protected newRegion = '';
  protected newFrom = '';

  /** How many classes would be taxed at 0 here — worth seeing at a glance. */
  protected readonly untaxed = computed(() => this.classes().filter(c => c.source === 'NONE').length);

  constructor() {
    effect(() => { if (this.storeId()) void this.loadCountries(); });
  }

  /** "18%", "5% up to 1000", "12% above 1000, KA only". */
  protected describe(r: TaxRateView): string {
    const parts = [`${r.ratePercent}%`];
    if (r.minItemValue) parts.push(`above ${r.minItemValue} per item`);
    if (r.region) parts.push(`${r.region} only`);
    return parts.join(', ');
  }

  protected async choose(country: string): Promise<void> {
    this.selected.set(country);
    await this.loadRates();
  }

  protected async addRate(): Promise<void> {
    const rate = Number(this.newRate);
    if (!this.newClass || this.newRate.trim() === '' || Number.isNaN(rate)) {
      this.error.set('Choose a tax class and enter a rate.');
      return;
    }
    const from = this.newFrom.trim() === '' ? null : Number(this.newFrom);
    await this.run(() => this.api.addTaxRate(this.storeId(), this.selected(), this.newClass, rate,
        this.newRegion.trim() || null, from),
      `${rate}% added for ${this.newClass} in ${this.selected()}.`);
    if (!this.error()) { this.newRate = ''; this.newRegion = ''; this.newFrom = ''; }
  }

  protected async removeRate(c: ClassRates, r: TaxRateView): Promise<void> {
    const last = c.effective.filter(x => x.storeOwned).length === 1;
    const confirmed = await this.confirmation.confirm({
      title: `Remove ${r.ratePercent}% for ${c.taxClassName}?`,
      message: last
        ? `It is this store's last rate for ${c.taxClassName} in ${this.selected()}, so the `
          + (c.platformRates.length ? 'platform rate applies again.' : 'class becomes untaxed here.')
        : 'The store\'s other rates for this class stay in place.',
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.run(() => this.api.removeTaxRate(this.storeId(), this.selected(), r.id),
      'Rate removed.');
  }

  private async loadCountries(): Promise<void> {
    try {
      const list = await this.api.countries(this.storeId());
      this.countries.set(list);
      if (list.length && !this.selected()) await this.choose(list[0].country);
    } catch (failure) { this.report(failure, 'The store\'s countries could not be loaded.'); }
  }

  private async loadRates(): Promise<void> {
    if (!this.selected()) return;
    this.loading.set(true);
    this.error.set(null);
    try {
      const rows = await this.api.tax(this.storeId(), this.selected());
      this.classes.set(rows);
      if (!this.newClass && rows.length) this.newClass = rows[0].taxClassCode;
    } catch (failure) { this.report(failure, 'Tax for this country could not be loaded.'); }
    finally { this.loading.set(false); }
  }

  private async run(action: () => Promise<void>, success: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.notifications.success(success);
      await this.loadRates();
    } catch (failure) { this.report(failure, 'That change was refused.'); }
    finally { this.busy.set(false); }
  }

  private report(failure: unknown, fallback: string): void {
    const message = (failure as { error?: { detail?: string } })?.error?.detail ?? fallback;
    this.error.set(message);
    this.notifications.error(message);
  }
}
