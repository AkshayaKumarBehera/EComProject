import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { CommerceContextService } from '../../core/commerce-context';
import { CartImpact } from '../../core/commerce-context.api';
import { CartStore } from '../../features/cart/cart.store';
import { StoreContextService } from '../../core/store-context';

interface CountryChoice {
  readonly code: string;
  readonly name: string;
  readonly marketCode: string;
  readonly currency: string;
}

/**
 * Where the shopper says where they are buying from.
 *
 * <p>Distinct from the site switcher beside it: that one changes brand and
 * navigates to another storefront's URL; this one stays on this storefront and
 * changes what it costs. Keeping them apart is the difference between "show me
 * the electronics site" and "price this in pounds".
 *
 * <h2>The bag is not a detail</h2>
 *
 * A market switch reprices an existing cart, and lines can become unavailable in
 * the new market. This component refuses to hide that: when anything changed,
 * the shopper sees exactly which lines and how, and the page only re-renders
 * once they have acknowledged it. A switcher that silently dropped a line would
 * send a shopper to checkout believing they were buying something that is no
 * longer in the bag.
 */
@Component({
  selector: 'app-market-selector',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './market-selector.html',
  styleUrl: './market-selector.scss',
})
export class MarketSelectorComponent {

  protected readonly commerce = inject(CommerceContextService);
  private readonly cart = inject(CartStore);
  private readonly store = inject(StoreContextService);

  protected readonly open = signal(false);
  protected readonly impact = signal<CartImpact | null>(null);

  /** Drafts, so nothing is applied until the shopper commits to the whole selection. */
  protected readonly draftMarket = signal<string | null>(null);
  protected readonly draftCountry = signal<string | null>(null);
  protected readonly draftCurrency = signal<string | null>(null);
  protected readonly draftLanguage = signal<string | null>(null);

  protected readonly market = computed(() => this.draftMarket() ?? this.commerce.marketCode());
  protected readonly country = computed(() => this.draftCountry() ?? this.commerce.country());
  protected readonly currency = computed(() => {
    if (this.draftCurrency()) return this.draftCurrency()!;
    const drafted = this.draftMarket();
    if (drafted && drafted !== this.commerce.marketCode()) {
      return this.commerce.markets().find(option => option.code === drafted)?.currency
        ?? this.commerce.currency();
    }
    return this.commerce.currency();
  });
  protected readonly language = computed(() => this.draftLanguage() ?? this.commerce.language());

  /**
   * The currencies the *drafted* market offers, not the current one.
   *
   * <p>Falls back to the current market's set until the shopper has drafted a
   * different market — the option list for an unpicked market is not known until
   * the server resolves it, and guessing would offer a currency that is then
   * refused on apply.
   */
  protected readonly currencies = computed(() => {
    const drafted = this.draftMarket();
    if (!drafted || drafted === this.commerce.marketCode()) return this.commerce.currencies();
    const option = this.commerce.markets().find(m => m.code === drafted);
    return option ? [option.currency] : this.commerce.currencies();
  });

  protected readonly languages = computed(() => this.commerce.languages());

  /**
   * Every country served by every active WebsiteMarket, flattened for shoppers.
   * Market remains implementation detail carried behind the choice: public URLs
   * are country-scoped, and labels such as "Gulf" are not delivery countries.
   */
  protected readonly countries = computed<readonly CountryChoice[]>(() => {
    const seen = new Set<string>();
    const choices: CountryChoice[] = [];
    for (const market of this.commerce.markets()) {
      for (const code of market.countries) {
        const normalized = code.toUpperCase();
        if (seen.has(normalized)) continue;
        seen.add(normalized);
        choices.push({
          code: normalized,
          // This storefront's navigation is English. Using the selected
          // commerce locale here made country names unexpectedly change to
          // "Indien", "Australien", etc. when a stale de-DE selection was
          // restored, even though the rest of the page remained English.
          name: countryName(normalized),
          marketCode: market.code,
          currency: market.currency,
        });
      }
    }
    return choices;
  });

  /** Only worth showing where there is more than one of something to pick. */
  protected readonly hasChoices = computed(() =>
    this.commerce.resolved()
    && (this.countries().length > 1 || this.commerce.currencies().length > 1
        || this.commerce.languages().length > 1));

  protected readonly summary = computed(() => {
    const selected = this.countries().find(option => option.code === this.commerce.country());
    const parts = [selected?.name ?? this.commerce.country() ?? '', this.commerce.currency()];
    return parts.filter(Boolean).join(' · ');
  });

  protected toggle(): void {
    const opening = !this.open();
    this.open.set(opening);
    if (opening) this.resetDrafts();
  }

  protected chooseCountry(option: CountryChoice): void {
    this.draftCountry.set(option.code);
    this.draftMarket.set(option.marketCode);
    // Country choices carry their market's commercial currency. Set it
    // explicitly even when the market code is unchanged: that repairs a stale
    // India/AUD browser selection rather than preserving it just because both
    // contexts happen to use the INDIA market code.
    this.draftCurrency.set(option.currency);
  }

  protected async apply(): Promise<void> {
    const impact = await this.commerce.select({
      marketCode: this.market() ?? undefined,
      country: this.country() ?? undefined,
      currency: this.currency() || undefined,
      // A different market may not support the current market's language.
      // Send a language only when the shopper explicitly drafted one; otherwise
      // let the target market resolve its own default.
      language: this.draftLanguage() ?? undefined,
      cartId: this.cart.cart()?.id,
    }).catch(() => undefined);

    // `select` has already put the message on `commerce.error()`; leaving the
    // panel open is what lets the shopper read it and pick something else.
    if (impact === undefined) return;

    this.open.set(false);
    if (impact?.requiresConfirmation) {
      this.impact.set(impact);
      return;
    }
    this.reload();
  }

  protected acknowledge(): void {
    this.impact.set(null);
    this.commerce.acknowledgeCartImpact();
    this.reload();
  }

  protected outcomeLabel(outcome: string): string {
    switch (outcome) {
      case 'REPRICED': return 'Price changed';
      case 'UNAVAILABLE': return 'Not sold here';
      case 'OUT_OF_STOCK': return 'Out of stock here';
      default: return 'Unchanged';
    }
  }

  private resetDrafts(): void {
    this.draftMarket.set(null);
    this.draftCountry.set(null);
    this.draftCurrency.set(null);
    this.draftLanguage.set(null);
  }

  /**
   * A full reload rather than a targeted refresh.
   *
   * <p>Every price, every delivery estimate and every promotion on the page was
   * resolved server-side under the old market, and they are spread across
   * components that each fetched their own. Re-rendering only some of them is
   * how a page ends up showing ₹ next to £ — the thing this whole feature exists
   * to prevent.
   */
  private reload(): void {
    location.assign(this.store.path(...StoreContextService.tailOf(location.pathname)));
  }
}

function countryName(code: string): string {
  try {
    return new Intl.DisplayNames(['en'], { type: 'region' }).of(code) ?? code;
  } catch {
    return code;
  }
}
