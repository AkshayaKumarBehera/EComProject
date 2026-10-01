import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export type WebsiteMarketStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';

/** Mirrors `WebsiteMarketAdminService.WebsiteMarketView`. */
export interface WebsiteMarketView {
  readonly id: string;
  readonly websiteId: string;
  readonly marketId: string;
  readonly marketCode: string;
  readonly marketName: string;
  readonly status: WebsiteMarketStatus;
  readonly isDefault: boolean;
  /** Null means inherit from the website, then the store. */
  readonly defaultCurrency: string | null;
  readonly defaultLanguage: string | null;
  readonly rowVersion: number;
  readonly createdAt: string;
  readonly updatedAt: string;
}

/**
 * One effective value and the level that decided it — §34.
 *
 * <p>The source is what makes this screen useful: "why is this market showing
 * USD" is answered by STORE vs WEBSITE vs WEBSITE_MARKET, and each sends an
 * operator somewhere different to fix it.
 */
export interface SourcedValue<T> {
  readonly value: T | null;
  readonly source: 'PLATFORM' | 'STORE' | 'WEBSITE' | 'WEBSITE_MARKET' | 'CUSTOMER_SELECTION';
}

export interface EffectiveConfiguration {
  readonly currency: SourcedValue<string>;
  readonly language: SourcedValue<string>;
  readonly country: SourcedValue<string>;
  readonly guestCheckout: SourcedValue<boolean>;
  readonly customerRegistration: SourcedValue<boolean>;
  readonly checkoutEnabled: SourcedValue<boolean>;
  readonly returnWindowDays: SourcedValue<number>;
  readonly supportedCurrencies: readonly string[];
  readonly supportedLanguages: readonly string[];
  readonly supportedCountries: readonly string[];
}

export interface ReadinessIssue {
  readonly check: string;
  readonly severity: 'BLOCKER' | 'WARNING';
  readonly detail: string;
}

export interface ReadinessReport {
  readonly websiteMarketId: string;
  readonly marketCode: string;
  readonly ready: boolean;
  readonly issues: readonly ReadinessIssue[];
}

/** The four collection overrides a market can apply — §32. */
export type ConfigurationKind = 'PAYMENT_METHOD' | 'DELIVERY_METHOD' | 'WAREHOUSE' | 'PROMOTION';

/** One entry in a market's override set. */
export interface AssignmentView {
  readonly targetId: string;
  readonly code: string;
  readonly name: string;
  readonly enabled: boolean;
  readonly order: number;
  readonly inherited: boolean;
}

/** One thing the website offers, which the market may keep or drop. */
export interface AvailableView {
  readonly targetId: string;
  readonly code: string;
  readonly name: string;
}

/**
 * Mirrors `WebsiteMarketConfigurationController.ConfigurationView`.
 *
 * <p>`inherited` is the state the whole screen turns on: true means this market
 * has no override and follows the website, which is different from an override
 * that happens to enable everything — the second stops tracking the website the
 * moment someone edits it.
 */
export interface ConfigurationView {
  readonly kind: ConfigurationKind;
  readonly assigned: readonly AssignmentView[];
  readonly available: readonly AvailableView[];
  readonly inherited: boolean;
}

export interface AssignmentRequest {
  readonly targetId: string;
  readonly enabled: boolean;
  readonly order: number;
}

@Injectable({ providedIn: 'root' })
export class WebsiteMarketsAdminApi {

  private readonly http = inject(HttpClient);

  private base(websiteId: string): string {
    return `/admin/v1/websites/${websiteId}/markets`;
  }

  list(websiteId: string): Promise<readonly WebsiteMarketView[]> {
    return firstValueFrom(this.http.get<readonly WebsiteMarketView[]>(this.base(websiteId)));
  }

  assign(websiteId: string, marketId: string): Promise<WebsiteMarketView> {
    return firstValueFrom(this.http.post<WebsiteMarketView>(this.base(websiteId), { marketId }));
  }

  configure(websiteId: string, websiteMarketId: string, defaultCurrency: string | null,
            defaultLanguage: string | null, expectedVersion: number): Promise<WebsiteMarketView> {
    return firstValueFrom(this.http.put<WebsiteMarketView>(
      `${this.base(websiteId)}/${websiteMarketId}`,
      { defaultCurrency, defaultLanguage, expectedVersion }));
  }

  changeStatus(websiteId: string, websiteMarketId: string,
               status: WebsiteMarketStatus): Promise<WebsiteMarketView> {
    return firstValueFrom(this.http.patch<WebsiteMarketView>(
      `${this.base(websiteId)}/${websiteMarketId}/status`, { status }));
  }

  setDefault(websiteId: string, websiteMarketId: string): Promise<WebsiteMarketView> {
    return firstValueFrom(this.http.patch<WebsiteMarketView>(
      `${this.base(websiteId)}/${websiteMarketId}/default`, {}));
  }

  remove(websiteId: string, websiteMarketId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(
      `${this.base(websiteId)}/${websiteMarketId}`));
  }

  effectiveConfiguration(websiteId: string, websiteMarketId: string): Promise<EffectiveConfiguration> {
    return firstValueFrom(this.http.get<EffectiveConfiguration>(
      `${this.base(websiteId)}/${websiteMarketId}/effective-configuration`));
  }

  readiness(websiteId: string, websiteMarketId: string): Promise<ReadinessReport> {
    return firstValueFrom(this.http.get<ReadinessReport>(
      `${this.base(websiteId)}/${websiteMarketId}/readiness`));
  }

  // ------------------------------------------------- collection overrides

  configuration(websiteId: string, websiteMarketId: string,
                kind: ConfigurationKind): Promise<ConfigurationView> {
    return firstValueFrom(this.http.get<ConfigurationView>(
      `${this.base(websiteId)}/${websiteMarketId}/configuration/${kind}`));
  }

  /** Replaces the override outright — the screen edits a list, so it sends a list. */
  setConfiguration(websiteId: string, websiteMarketId: string, kind: ConfigurationKind,
                   assignments: readonly AssignmentRequest[]): Promise<ConfigurationView> {
    return firstValueFrom(this.http.put<ConfigurationView>(
      `${this.base(websiteId)}/${websiteMarketId}/configuration/${kind}`, { assignments }));
  }

  /**
   * Drops the override so the market follows the website again.
   *
   * <p>Deliberately not `setConfiguration(..., [])`: an empty override means
   * "this market offers none", which is the opposite of inheriting.
   */
  resetConfiguration(websiteId: string, websiteMarketId: string,
                     kind: ConfigurationKind): Promise<ConfigurationView> {
    return firstValueFrom(this.http.delete<ConfigurationView>(
      `${this.base(websiteId)}/${websiteMarketId}/configuration/${kind}`));
  }
}
