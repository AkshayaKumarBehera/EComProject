import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

export interface AttributeRequest {
  readonly type: 'OPTION' | 'TEXT' | 'NUMBER' | 'FLAG' | 'DATE';
  readonly locale?: string;
  readonly text?: string;
  readonly number?: number;
  readonly flag?: boolean;
  readonly date?: string;
  readonly optionCode?: string;
}

export interface AdminProductSummary {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly gender: string | null;
}

@Injectable({ providedIn: 'root' })
export class CatalogAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/catalog';

  /** Every product, any status — unlike the storefront's own search, which only shows what's published. */
  list(page: number, size: number, q?: string): Promise<AdminPage<AdminProductSummary>> {
    return firstValueFrom(this.http.get<AdminPage<AdminProductSummary>>(`${this.base}/products`,
      { params: q ? { page, size, q } : { page, size } }));
  }

  one(code: string): Promise<AdminProductSummary> {
    return firstValueFrom(this.http.get<AdminProductSummary>(`${this.base}/products/${code}`));
  }

  publish(code: string, storeCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/publish`, { storeCode }));
  }

  unpublish(code: string, storeCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/unpublish`, { storeCode }));
  }

  replaceAttribute(code: string, attribute: string, request: AttributeRequest): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/products/${code}/attributes/${attribute}`, request));
  }

  addAttribute(code: string, attribute: string, request: AttributeRequest): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/attributes/${attribute}`, request));
  }

  addCategory(code: string, categoryCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/categories`, { categoryCode }));
  }

  registerMedia(storageKey: string, mimeType: string, width?: number, height?: number): Promise<string> {
    return firstValueFrom(this.http.post<{ mediaId: string }>(`${this.base}/media`,
      { storageKey, mimeType, width, height })).then(r => r.mediaId);
  }

  attachMedia(code: string, mediaId: string, usage: string, position: number,
              variantId?: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/media`,
      { mediaId, variantId, usage, position }));
  }

  addReference(code: string, targetCode: string, referenceType: string, position: number): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/references`,
      { targetCode, referenceType, position }));
  }

  removeReference(code: string, targetCode: string, referenceType: string, position: number): Promise<void> {
    return firstValueFrom(this.http.request<void>('DELETE', `${this.base}/products/${code}/references`,
      { body: { targetCode, referenceType, position } }));
  }
}
