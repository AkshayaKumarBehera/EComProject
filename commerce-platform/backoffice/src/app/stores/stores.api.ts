import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `StoreAdminService.TaxConfiguration` — India-GST tax display/estimation policy. */
export interface TaxConfiguration {
  readonly netPricing: boolean;
  readonly externalTaxEnabled: boolean;
  readonly taxEstimationEnabled: boolean;
}

/** Mirrors `StoreAdminService.CheckoutConfiguration` — checkout and fulfilment policy. */
export interface CheckoutConfiguration {
  readonly orderProcessCode: string;
  readonly returnProcessCode: string;
  readonly codEnabled: boolean;
  readonly codSurcharge: number;
  readonly codMaxOrderValue: number | null;
  readonly customerAllowedToIgnoreSuggestions: boolean;
  readonly captchaCheckEnabled: boolean;
  readonly expressCheckoutEnabled: boolean;
  readonly checkoutFlowGroup: string | null;
  readonly pickupInStoreMode: 'DISABLED' | 'ENABLED' | 'DISPLAY_ONLY';
  readonly requestedRetrievalDateEnabled: boolean;
}

/** Mirrors `StoreAdminService.StoreView` — a sales channel/storefront brand, never a physical location. */
export interface StoreView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly defaultLocale: string;
  readonly defaultCurrency: string;
  readonly country: string;
  readonly timezone: string;
  readonly returnWindowDays: number;
  readonly status: 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
  readonly active: boolean;
  /** Storefront token set; must match a theme shipped in the storefront bundle. */
  readonly themeCode: string;
  /** First URL segment that selects this store; null means it has no storefront URL. */
  readonly urlPath: string | null;
  readonly defaultSite: boolean;
  readonly websiteCount: number;
  readonly createdAt: string;
  readonly updatedAt: string;
  readonly taxConfiguration: TaxConfiguration;
  readonly configuration: CheckoutConfiguration;
  readonly rowVersion: number;
}

export interface StorePage {
  readonly data: readonly StoreView[];
  readonly page: { readonly number: number; readonly size: number; readonly totalElements: number; readonly totalPages: number };
}

/** Which captcha provider the deployment has; chosen per deployment, not per store. */
export interface CaptchaStatus {
  readonly configured: boolean;
  /** recaptcha | hcaptcha | turnstile; null when none is configured. */
  readonly provider: string | null;
}

@Injectable({ providedIn: 'root' })
export class StoresAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/stores';

  list(params: { q?: string; status?: string; country?: string; page?: number; size?: number;
                 sort?: string; direction?: string } = {}): Promise<StorePage> {
    const query = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') query.set(key, String(value));
    });
    return firstValueFrom(this.http.get<StorePage>(`${this.base}?${query}`));
  }

  one(code: string): Promise<StoreView> {
    return firstValueFrom(this.http.get<StoreView>(`${this.base}/${code}`));
  }

  create(code: string, name: string, defaultLocale: string, defaultCurrency: string,
         country: string, timezone: string, returnWindowDays: number): Promise<StoreView> {
    return firstValueFrom(this.http.post<StoreView>(this.base,
      { code, name, defaultLocale, defaultCurrency, country, timezone, returnWindowDays }));
  }

  update(code: string, name: string, country: string, timezone: string,
         returnWindowDays: number, themeCode: string, urlPath: string,
         expectedVersion: number): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/${code}`,
      { name, country, timezone, returnWindowDays, themeCode, urlPath, expectedVersion }));
  }

  updateTax(code: string, config: TaxConfiguration, expectedVersion: number): Promise<StoreView> {
    return firstValueFrom(this.http.put<StoreView>(`${this.base}/${code}/tax`, { ...config, expectedVersion }));
  }

  captchaStatus(storeId: string): Promise<CaptchaStatus> {
    return firstValueFrom(this.http.get<CaptchaStatus>(`${this.base}/${storeId}/captcha`));
  }

  updateConfiguration(code: string, config: CheckoutConfiguration, expectedVersion: number): Promise<StoreView> {
    return firstValueFrom(this.http.put<StoreView>(`${this.base}/${code}/configuration`,
      { ...config, expectedVersion }));
  }

  activate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/activate`, {}));
  }

  deactivate(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${code}/deactivate`, {}));
  }

  changeStatus(code: string, status: StoreView['status']): Promise<StoreView> {
    return firstValueFrom(this.http.patch<StoreView>(`${this.base}/${code}/status`, { status }));
  }

  duplicate(code: string, newCode: string, name: string): Promise<StoreView> {
    return firstValueFrom(this.http.post<StoreView>(`${this.base}/${code}/duplicate`, { code: newCode, name }));
  }

  delete(code: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${this.base}/${code}`));
  }

  // ---------------------------------------------------------- navigation

  /**
   * Every category and where it stands in this store's menu.
   *
   * <p>Not just the decisions: the categories that are *out* of the menu are
   * the point of the screen, and each has to say whether it is out because
   * somebody chose that or because the catalogue implies it.
   */
  navigationStanding(storeId: string): Promise<NavigationStanding[]> {
    return firstValueFrom(this.http.get<NavigationStanding[]>(
      `/admin/v1/stores/${storeId}/navigation/standing`));
  }

  showInNavigation(storeId: string, code: string): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`/admin/v1/stores/${storeId}/navigation/${code}/show`, {}));
  }

  hideFromNavigation(storeId: string, code: string): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`/admin/v1/stores/${storeId}/navigation/${code}/hide`, {}));
  }

  /** Back to deriving — which may well hide it, and that is intended. */
  deriveNavigation(storeId: string, code: string): Promise<void> {
    return firstValueFrom(
      this.http.delete<void>(`/admin/v1/stores/${storeId}/navigation/${code}`));
  }
}

/**
 * @param decided null when nobody has chosen and the category derives.
 * @param visible what the storefront renders, decision applied.
 */
export interface NavigationStanding {
  readonly categoryId: string;
  readonly categoryCode: string;
  readonly name: string;
  readonly visible: boolean;
  readonly decided: boolean | null;
}
