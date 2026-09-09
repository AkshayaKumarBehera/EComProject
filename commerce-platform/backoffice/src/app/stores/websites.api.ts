import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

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
}
