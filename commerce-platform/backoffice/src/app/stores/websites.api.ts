import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';
import { AdminPublicationRow } from '../catalog/catalog.api';

export type WebsiteStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';

/** Mirrors `WebsiteAdminService.WebsiteView` — a customer-facing storefront belonging to a Store. */
export interface WebsiteView {
  readonly id: string;
  readonly storeId: string;
  readonly storeCode: string;
  readonly code: string;
  readonly name: string;
  readonly status: WebsiteStatus;
  readonly websiteType: string | null;
  readonly domain: string;
  readonly baseUrl: string;
  readonly secureUrl: string | null;
  readonly defaultLocale: string;
  readonly defaultCurrency: string;
  readonly country: string;
  readonly region: string | null;
  readonly timezone: string;
  readonly contactEmail: string | null;
  readonly contactPhone: string | null;
  readonly logoMediaId: string | null;
  readonly faviconMediaId: string | null;
  /** Null inherits the store's theme. */
  readonly themeCode: string | null;
  readonly seoTitle: string | null;
  readonly seoDescription: string | null;
  readonly checkoutEnabled: boolean;
  readonly guestCheckoutEnabled: boolean;
  readonly customerRegistrationEnabled: boolean;
  readonly rowVersion: number;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface WebsitePage {
  readonly items: readonly WebsiteView[];
  readonly totalCount: number;
  readonly page: number;
  readonly size: number;
}

/** Mirrors `WebsiteDomainService.DomainView`. */
export interface WebsiteDomainView {
  readonly id: string;
  readonly websiteId: string;
  readonly domain: string;
  readonly primary: boolean;
  readonly verified: boolean;
  readonly verifiedAt: string | null;
  readonly createdAt: string;
}

/** Mirrors `WebsiteLocalizationService.LanguageAssignment`. */
export interface WebsiteLanguageAssignment {
  readonly locale: string;
  readonly enabled: boolean;
  readonly isDefault: boolean;
}

/** Mirrors `WebsiteLocalizationService.CurrencyAssignment`. */
export interface WebsiteCurrencyAssignment {
  readonly currency: string;
  readonly enabled: boolean;
  readonly isDefault: boolean;
}

/** Mirrors `WebsiteCommerceMethodsService.MerchantAccountRef`. */
export interface MerchantAccountRef {
  readonly id: string;
  readonly gateway: string;
  readonly merchantId: string;
  readonly active: boolean;
}

/** Mirrors `WebsiteCommerceMethodsService.DeliveryModeRef`. */
export interface DeliveryModeRef {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly active: boolean;
}

/** Mirrors `WebsiteCommerceMethodsService.PaymentMethodView`. */
export interface PaymentMethodView {
  readonly id: string;
  readonly websiteId: string;
  readonly merchantAccountId: string;
  readonly gateway: string;
  readonly merchantId: string;
  readonly displayOrder: number;
  readonly isDefault: boolean;
  readonly enabled: boolean;
}

/** Mirrors `WebsiteCommerceMethodsService.DeliveryMethodView`. */
export interface DeliveryMethodView {
  readonly id: string;
  readonly websiteId: string;
  readonly deliveryModeId: string;
  readonly deliveryModeCode: string;
  readonly deliveryModeName: string;
  readonly displayOrder: number;
  readonly isDefault: boolean;
  readonly enabled: boolean;
}

export interface WebsiteFields {
  readonly code: string;
  readonly name: string;
  readonly websiteType: string | null;
  readonly domain: string;
  readonly baseUrl: string;
  readonly secureUrl: string | null;
  readonly defaultLocale: string;
  readonly defaultCurrency: string;
  readonly country: string;
  readonly region: string | null;
  readonly timezone: string | null;
  readonly contactEmail: string | null;
  readonly contactPhone: string | null;
  readonly logoMediaId: string | null;
  readonly faviconMediaId: string | null;
  /** Empty string or null inherits the store's theme. */
  readonly themeCode: string | null;
  readonly seoTitle: string | null;
  readonly seoDescription: string | null;
  readonly checkoutEnabled: boolean;
  readonly guestCheckoutEnabled: boolean;
  readonly customerRegistrationEnabled: boolean;
}

@Injectable({ providedIn: 'root' })
export class WebsitesAdminApi {

  private readonly http = inject(HttpClient);

  listByStore(storeId: string, page = 0, size = 20): Promise<WebsitePage> {
    return firstValueFrom(this.http.get<WebsitePage>(`/admin/v1/stores/${storeId}/websites`,
      { params: { page, size } }));
  }

  get(websiteId: string): Promise<WebsiteView> {
    return firstValueFrom(this.http.get<WebsiteView>(`/admin/v1/websites/${websiteId}`));
  }

  create(storeId: string, fields: WebsiteFields): Promise<WebsiteView> {
    return firstValueFrom(this.http.post<WebsiteView>(`/admin/v1/stores/${storeId}/websites`, fields));
  }

  update(websiteId: string, expectedVersion: number, fields: WebsiteFields): Promise<WebsiteView> {
    return firstValueFrom(this.http.put<WebsiteView>(`/admin/v1/websites/${websiteId}`,
      { expectedVersion, ...fields }));
  }

  changeStatus(websiteId: string, status: WebsiteStatus): Promise<WebsiteView> {
    return firstValueFrom(this.http.patch<WebsiteView>(`/admin/v1/websites/${websiteId}/status`, { status }));
  }

  // ------------------------------------------------------------- domains

  listDomains(websiteId: string): Promise<readonly WebsiteDomainView[]> {
    return firstValueFrom(this.http.get<readonly WebsiteDomainView[]>(`/admin/v1/websites/${websiteId}/domains`));
  }

  addDomain(websiteId: string, domain: string): Promise<WebsiteDomainView> {
    return firstValueFrom(this.http.post<WebsiteDomainView>(`/admin/v1/websites/${websiteId}/domains`, { domain }));
  }

  removeDomain(websiteId: string, domainId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/websites/${websiteId}/domains/${domainId}`));
  }

  setPrimaryDomain(websiteId: string, domainId: string): Promise<WebsiteDomainView> {
    return firstValueFrom(this.http.patch<WebsiteDomainView>(
      `/admin/v1/websites/${websiteId}/domains/${domainId}/primary`, {}));
  }

  verifyDomain(websiteId: string, domainId: string): Promise<WebsiteDomainView> {
    return firstValueFrom(this.http.post<WebsiteDomainView>(
      `/admin/v1/websites/${websiteId}/domains/${domainId}/verify`, {}));
  }

  // --------------------------------------------------- languages/currencies

  listLanguages(websiteId: string): Promise<readonly WebsiteLanguageAssignment[]> {
    return firstValueFrom(this.http.get<readonly WebsiteLanguageAssignment[]>(
      `/admin/v1/websites/${websiteId}/languages`));
  }

  addLanguage(websiteId: string, locale: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/websites/${websiteId}/languages`, { locale }));
  }

  removeLanguage(websiteId: string, locale: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/websites/${websiteId}/languages/${locale}`));
  }

  setDefaultLanguage(websiteId: string, locale: string): Promise<void> {
    return firstValueFrom(this.http.patch<void>(
      `/admin/v1/websites/${websiteId}/languages/${locale}/default`, {}));
  }

  setLanguageEnabled(websiteId: string, locale: string, enabled: boolean): Promise<void> {
    return firstValueFrom(this.http.patch<void>(
      `/admin/v1/websites/${websiteId}/languages/${locale}/enabled`, { enabled }));
  }

  listCurrencies(websiteId: string): Promise<readonly WebsiteCurrencyAssignment[]> {
    return firstValueFrom(this.http.get<readonly WebsiteCurrencyAssignment[]>(
      `/admin/v1/websites/${websiteId}/currencies`));
  }

  addCurrency(websiteId: string, currency: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/websites/${websiteId}/currencies`, { currency }));
  }

  removeCurrency(websiteId: string, currency: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/websites/${websiteId}/currencies/${currency}`));
  }

  setDefaultCurrency(websiteId: string, currency: string): Promise<void> {
    return firstValueFrom(this.http.patch<void>(
      `/admin/v1/websites/${websiteId}/currencies/${currency}/default`, {}));
  }

  setCurrencyEnabled(websiteId: string, currency: string, enabled: boolean): Promise<void> {
    return firstValueFrom(this.http.patch<void>(
      `/admin/v1/websites/${websiteId}/currencies/${currency}/enabled`, { enabled }));
  }

  // ---------------------------------------------------------------- catalog

  /** {@link CatalogAdminApi.publications}'s own shape, one level down at the Website. */
  catalog(websiteId: string, page: number, size: number, q?: string): Promise<AdminPage<AdminPublicationRow>> {
    const params: Record<string, string | number> = q ? { page, size, q } : { page, size };
    return firstValueFrom(this.http.get<AdminPage<AdminPublicationRow>>(
      `/admin/v1/websites/${websiteId}/products`, { params }));
  }

  publishToCatalog(websiteId: string, code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/websites/${websiteId}/products/${code}/publish`, {}));
  }

  unpublishFromCatalog(websiteId: string, code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/websites/${websiteId}/products/${code}/unpublish`, {}));
  }

  // --------------------------------------------------------- payment methods

  availablePaymentMethods(websiteId: string): Promise<readonly MerchantAccountRef[]> {
    return firstValueFrom(this.http.get<readonly MerchantAccountRef[]>(
      `/admin/v1/websites/${websiteId}/payment-methods/available`));
  }

  paymentMethods(websiteId: string): Promise<readonly PaymentMethodView[]> {
    return firstValueFrom(this.http.get<readonly PaymentMethodView[]>(
      `/admin/v1/websites/${websiteId}/payment-methods`));
  }

  addPaymentMethod(websiteId: string, merchantAccountId: string): Promise<PaymentMethodView> {
    return firstValueFrom(this.http.post<PaymentMethodView>(
      `/admin/v1/websites/${websiteId}/payment-methods`, { merchantAccountId }));
  }

  removePaymentMethod(websiteId: string, paymentMethodId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(
      `/admin/v1/websites/${websiteId}/payment-methods/${paymentMethodId}`));
  }

  setDefaultPaymentMethod(websiteId: string, paymentMethodId: string): Promise<PaymentMethodView> {
    return firstValueFrom(this.http.patch<PaymentMethodView>(
      `/admin/v1/websites/${websiteId}/payment-methods/${paymentMethodId}/default`, {}));
  }

  setPaymentMethodEnabled(websiteId: string, paymentMethodId: string, enabled: boolean): Promise<PaymentMethodView> {
    return firstValueFrom(this.http.patch<PaymentMethodView>(
      `/admin/v1/websites/${websiteId}/payment-methods/${paymentMethodId}/enabled`, { enabled }));
  }

  // -------------------------------------------------------- delivery methods

  availableDeliveryMethods(websiteId: string): Promise<readonly DeliveryModeRef[]> {
    return firstValueFrom(this.http.get<readonly DeliveryModeRef[]>(
      `/admin/v1/websites/${websiteId}/delivery-methods/available`));
  }

  deliveryMethods(websiteId: string): Promise<readonly DeliveryMethodView[]> {
    return firstValueFrom(this.http.get<readonly DeliveryMethodView[]>(
      `/admin/v1/websites/${websiteId}/delivery-methods`));
  }

  addDeliveryMethod(websiteId: string, deliveryModeId: string): Promise<DeliveryMethodView> {
    return firstValueFrom(this.http.post<DeliveryMethodView>(
      `/admin/v1/websites/${websiteId}/delivery-methods`, { deliveryModeId }));
  }

  removeDeliveryMethod(websiteId: string, deliveryMethodId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(
      `/admin/v1/websites/${websiteId}/delivery-methods/${deliveryMethodId}`));
  }

  setDefaultDeliveryMethod(websiteId: string, deliveryMethodId: string): Promise<DeliveryMethodView> {
    return firstValueFrom(this.http.patch<DeliveryMethodView>(
      `/admin/v1/websites/${websiteId}/delivery-methods/${deliveryMethodId}/default`, {}));
  }

  setDeliveryMethodEnabled(websiteId: string, deliveryMethodId: string, enabled: boolean): Promise<DeliveryMethodView> {
    return firstValueFrom(this.http.patch<DeliveryMethodView>(
      `/admin/v1/websites/${websiteId}/delivery-methods/${deliveryMethodId}/enabled`, { enabled }));
  }
}

/**
 * Themes the storefront bundle ships.
 *
 * <p>Codes, not colours: the tokens live in the storefront beside the
 * components that consume them, and a list of hex values here would be a
 * second, competing source of design truth. Each must match a
 * `theme/<code>/tokens.scss` in that bundle.
 */
export const STOREFRONT_THEMES: readonly { code: string; label: string }[] = [
  { code: 'kala', label: 'Kalā — apparel' },
  { code: 'electronics', label: 'Electronics' },
];
