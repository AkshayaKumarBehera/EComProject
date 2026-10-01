import { Component, ChangeDetectionStrategy, inject, input, signal, computed, effect } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StoreCountryApi, StoreCountry, CountryMethod } from './store-country.api';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { formatMoney } from '../shared/money';

/** One editable tier while it is being typed — strings, so a half-typed number is allowed. */
interface DraftRung { from: string; cost: string; }

/**
 * Shipping methods for one country of a Base Store.
 *
 * <p>Each country either follows the store-wide setup or overrides it — per
 * method, for whether it is offered, and for its price tiers. The table always
 * shows the result after inheritance, because "what will a shopper in France
 * actually see" is the question; which layer produced it is shown beside it.
 */
@Component({
  selector: 'app-store-delivery-countries',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LoadingIndicatorComponent],
  templateUrl: './store-delivery-countries.html',
  styleUrl: './store-country.scss',
})
export class StoreDeliveryCountriesComponent {
  readonly storeId = input.required<string>();

  private readonly api = inject(StoreCountryApi);
  private readonly notifications = inject(NotificationService);

  protected readonly countries = signal<readonly StoreCountry[]>([]);
  protected readonly selected = signal<string>('');
  protected readonly methods = signal<readonly CountryMethod[]>([]);
  protected readonly loading = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Which method's tiers are open for editing, and the tiers being typed. */
  protected readonly editing = signal<string | null>(null);
  protected draft: DraftRung[] = [];

  protected readonly current = computed(() =>
    this.countries().find(c => c.country === this.selected()) ?? null);

  constructor() {
    effect(() => { if (this.storeId()) void this.loadCountries(); });
  }

  protected money(amount: number, currency: string): string {
    return formatMoney(amount, currency);
  }

  /** "₹99 under ₹999 · free from ₹999" — the ladder in one line. */
  protected summary(m: CountryMethod): string {
    if (!m.rungs.length) return 'No price tiers in ' + m.currency;
    return m.rungs.map((r, i) => {
      const next = m.rungs[i + 1];
      const price = r.cost === 0 ? 'free' : this.money(r.cost, m.currency);
      if (r.minOrderValue === 0 && next) return `${price} under ${this.money(next.minOrderValue, m.currency)}`;
      if (r.minOrderValue === 0) return price;
      return `${price} from ${this.money(r.minOrderValue, m.currency)}`;
    }).join(' · ');
  }

  protected async choose(country: string): Promise<void> {
    this.selected.set(country);
    this.editing.set(null);
    await this.loadMethods();
  }

  protected async setAvailability(m: CountryMethod, value: string): Promise<void> {
    const offered = value === 'INHERIT' ? null : value === 'OFFERED';
    await this.run(() => this.api.setAvailability(this.storeId(), this.selected(), m.modeCode, offered),
      offered === null ? `${m.name} follows the store-wide setting in ${this.selected()}.`
        : `${m.name} is ${offered ? 'offered' : 'not offered'} in ${this.selected()}.`);
  }

  protected startEditing(m: CountryMethod): void {
    this.editing.set(m.modeCode);
    // Start from what is in force here, so changing one tier does not mean
    // retyping the rest.
    this.draft = m.rungs.length
      ? m.rungs.map(r => ({ from: String(r.minOrderValue), cost: String(r.cost) }))
      : [{ from: '0', cost: '' }];
  }

  protected addTier(): void { this.draft = [...this.draft, { from: '', cost: '' }]; }
  protected removeTier(i: number): void { this.draft = this.draft.filter((_, j) => j !== i); }

  protected async saveTiers(m: CountryMethod): Promise<void> {
    const rungs = this.draft
      .filter(d => d.from.trim() !== '' || d.cost.trim() !== '')
      .map(d => ({ minOrderValue: Number(d.from), cost: Number(d.cost) }));
    if (rungs.some(r => Number.isNaN(r.minOrderValue) || Number.isNaN(r.cost))) {
      this.error.set('Every tier needs a number in both columns.');
      return;
    }
    rungs.sort((a, b) => a.minOrderValue - b.minOrderValue);
    await this.run(() => this.api.replaceRates(this.storeId(), this.selected(), m.modeCode,
      m.currency, rungs), `${m.name} tiers saved for ${this.selected()}.`);
    if (!this.error()) this.editing.set(null);
  }

  /** Drops this country's own tiers so the store-wide ladder applies again. */
  protected async useStoreWide(m: CountryMethod): Promise<void> {
    await this.run(() => this.api.replaceRates(this.storeId(), this.selected(), m.modeCode,
      m.currency, []), `${m.name} in ${this.selected()} uses the store-wide tiers again.`);
    this.editing.set(null);
  }

  private async loadCountries(): Promise<void> {
    try {
      const list = await this.api.countries(this.storeId());
      this.countries.set(list);
      if (list.length && !this.selected()) await this.choose(list[0].country);
    } catch (failure) { this.report(failure, 'The store\'s countries could not be loaded.'); }
  }

  private async loadMethods(): Promise<void> {
    const c = this.current();
    if (!c) return;
    this.loading.set(true);
    this.error.set(null);
    try {
      this.methods.set(await this.api.delivery(this.storeId(), c.country, c.currency));
    } catch (failure) { this.report(failure, 'Shipping for this country could not be loaded.'); }
    finally { this.loading.set(false); }
  }

  private async run(action: () => Promise<void>, success: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.notifications.success(success);
      await this.loadMethods();
    } catch (failure) { this.report(failure, 'That change was refused.'); }
    finally { this.busy.set(false); }
  }

  private report(failure: unknown, fallback: string): void {
    const message = (failure as { error?: { detail?: string } })?.error?.detail ?? fallback;
    this.error.set(message);
    this.notifications.error(message);
  }
}
