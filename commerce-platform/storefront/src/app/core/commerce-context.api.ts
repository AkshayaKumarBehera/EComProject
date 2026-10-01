import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, firstValueFrom, of, timeout } from 'rxjs';

/** Mirrors `CommerceContextController.MarketOption`. */
export interface MarketOption {
  readonly code: string;
  readonly name: string;
  readonly urlPrefix: string;
  readonly isDefault: boolean;
  readonly country: string;
  readonly currency: string;
  readonly countries: readonly string[];
}

/** The header names the server expects a selection to arrive on. */
export interface SelectionHeaders {
  readonly market: string;
  readonly currency: string;
  readonly language: string;
  readonly country: string;
}

/** Mirrors `CommerceContextController.ContextView`. */
export interface CommerceContextView {
  readonly storeCode: string;
  readonly marketCode: string | null;
  readonly marketUrlPrefix: string | null;
  readonly country: string | null;
  readonly currency: string;
  readonly language: string;
  readonly supportedCurrencies: readonly string[];
  readonly supportedLanguages: readonly string[];
  readonly supportedCountries: readonly string[];
  readonly markets: readonly MarketOption[];
  readonly headers: SelectionHeaders;
}

/** Mirrors `CommerceContextController.CartLine`. */
export interface CartLineImpact {
  readonly cartEntryId: string;
  readonly sku: string;
  readonly outcome: 'KEPT' | 'REPRICED' | 'UNAVAILABLE' | 'OUT_OF_STOCK';
  readonly previousAmount: number | null;
  readonly newAmount: number | null;
  readonly availableQuantity: number;
}

/** Mirrors `CommerceContextController.CartImpact`. */
export interface CartImpact {
  readonly cartId: string;
  readonly fromCurrency: string;
  readonly toCurrency: string;
  readonly requiresConfirmation: boolean;
  readonly lines: readonly CartLineImpact[];
}

/** Mirrors `CommerceContextController.ContextChanged`. */
export interface ContextChanged {
  readonly context: CommerceContextView;
  readonly cart: CartImpact | null;
}

export interface ContextSelection {
  readonly marketCode?: string;
  readonly currency?: string;
  readonly language?: string;
  readonly country?: string;
  readonly cartId?: string;
}

/** Same deadline and the same reasoning as `StoreContextApi` — see its note. */
const CONTEXT_TIMEOUT_MS = 2000;

/**
 * The market, country, currency and language the storefront is trading in.
 *
 * <p>Read at bootstrap alongside the store's identity, and written whenever the
 * shopper uses a selector. The write is not fire-and-forget: it is the call that
 * reprices the cart, and its answer is what the shopper has to be shown.
 */
@Injectable({ providedIn: 'root' })
export class CommerceContextApi {

  private readonly http = inject(HttpClient);

  /**
   * Resolves to `null` rather than rejecting. A site with no markets configured
   * yet still has a catalogue to render; the selectors simply do not appear.
   */
  current(): Promise<CommerceContextView | null> {
    return firstValueFrom(
      this.http.get<CommerceContextView>('/storefront/v1/context').pipe(
        timeout(CONTEXT_TIMEOUT_MS),
        catchError(() => of(null))));
  }

  /**
   * Unlike the read, this one rejects.
   *
   * <p>A refused selection has to reach the shopper. Swallowing it would leave
   * the currency switcher looking like it worked while every price on the page
   * stayed as it was — and if a cart was in play, it would hide the fact that
   * the repricing never happened.
   */
  select(selection: ContextSelection): Promise<ContextChanged> {
    return firstValueFrom(this.http.put<ContextChanged>('/storefront/v1/context', selection));
  }
}
