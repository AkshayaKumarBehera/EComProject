import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

export type MediaType = 'PRODUCT_IMAGE' | 'CATEGORY_IMAGE' | 'BRAND_IMAGE' | 'SWATCH' | 'BANNER' | 'VIDEO' | 'DOCUMENT';
export type MediaStatus = 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'DELETED';
export type TargetType = 'PRODUCT' | 'CATEGORY' | 'BRAND';

/** Mirrors `media.api.MediaAssetView` — URLs and variant dimensions already resolved, never a raw storage key. */
export interface MediaAssetView {
  readonly id: string;
  readonly fileName: string | null;
  readonly mimeType: string;
  readonly mediaType: MediaType;
  readonly status: MediaStatus;
  readonly width: number | null;
  readonly height: number | null;
  readonly sizeBytes: number | null;
  readonly altText: string | null;
  readonly title: string | null;
  readonly uploadedBy: string | null;
  readonly createdAt: string;
  readonly storageProvider: string;
  readonly variantUrls: Readonly<Record<string, string>>;
  readonly variantDimensions: Readonly<Record<string, { width: number; height: number }>>;
}

/** Mirrors `media.api.MediaAssignmentView`. */
export interface MediaAssignmentView {
  readonly assignmentId: string;
  readonly asset: MediaAssetView;
  readonly targetType: TargetType;
  readonly targetId: string;
  readonly variantId: string | null;
  readonly usage: string;
  readonly position: number;
  readonly primary: boolean;
}

export interface MediaSearchFilters {
  readonly query?: string;
  readonly mediaType?: MediaType;
  readonly status?: MediaStatus;
  readonly uploadedBy?: string;
  readonly createdFrom?: string;
  readonly createdTo?: string;
}

/** Mirrors `media.api.MediaConfigurationView`. */
export interface MediaConfigurationView {
  readonly version: number;
  readonly storageProvider: string;
  readonly baseUrl: string;
  readonly cdnUrl: string;
  readonly publicBaseUrl: string;
  readonly originalPath: string;
  readonly thumbnailPath: string;
  readonly smallPath: string;
  readonly mediumPath: string;
  readonly largePath: string;
  readonly maxFileSizeBytes: number;
  readonly allowedMimeTypes: readonly string[];
  readonly variantSettings: Readonly<Record<string, { width: number; height: number }>>;
  /** Where bytes actually live for the local/s3 provider respectively — never a credential. */
  readonly localRootDirectory: string;
  readonly s3Bucket: string;
  readonly s3Region: string;
  readonly s3EndpointOverride: string;
  readonly overriddenFields: readonly string[];
  readonly lastUpdatedBy: string | null;
  readonly lastUpdatedAt: string | null;
}

export interface MediaConfigurationUpdate {
  readonly expectedVersion: number;
  readonly storageProvider?: string | null;
  readonly baseUrl?: string | null;
  readonly cdnUrl?: string | null;
  readonly publicBaseUrl?: string | null;
  readonly originalPath?: string | null;
  readonly thumbnailPath?: string | null;
  readonly smallPath?: string | null;
  readonly mediumPath?: string | null;
  readonly largePath?: string | null;
  readonly maxFileSizeBytes?: number | null;
  readonly allowedMimeTypes?: readonly string[] | null;
  readonly variantSettings?: Readonly<Record<string, { width: number; height: number }>> | null;
  readonly localRootDirectory?: string | null;
  readonly s3Bucket?: string | null;
  readonly s3Region?: string | null;
  readonly s3EndpointOverride?: string | null;
  readonly clearedFields?: readonly string[];
  readonly reason: string;
}

export interface ValidationResult {
  readonly valid: boolean;
  readonly errors: readonly string[];
  readonly warnings: readonly string[];
}

export interface ConnectivityResult {
  readonly healthy: boolean;
  readonly message: string;
}

export interface AuditEntryView {
  readonly id: string;
  readonly staffEmail: string;
  readonly action: string;
  readonly detail: Record<string, unknown>;
  readonly createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class MediaAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/media';

  // ------------------------------------------------------------- library

  search(filters: MediaSearchFilters, page: number, size: number): Promise<AdminPage<MediaAssetView>> {
    const params: Record<string, string | number> = { page, size };
    for (const [key, value] of Object.entries(filters)) {
      if (value) params[key] = value;
    }
    return firstValueFrom(this.http.get<{ items: readonly MediaAssetView[]; totalCount: number }>(this.base, { params }))
      .then(r => ({ items: r.items, totalCount: r.totalCount, page, size }));
  }

  upload(file: File, mediaType: MediaType, altText?: string, title?: string): Promise<MediaAssetView> {
    const body = new FormData();
    body.append('file', file, file.name);
    body.append('mediaType', mediaType);
    if (altText) body.append('altText', altText);
    if (title) body.append('title', title);
    return firstValueFrom(this.http.post<MediaAssetView>(this.base, body));
  }

  get(id: string): Promise<MediaAssetView> {
    return firstValueFrom(this.http.get<MediaAssetView>(`${this.base}/${id}`));
  }

  updateMetadata(id: string, altText: string | null, title: string | null): Promise<MediaAssetView> {
    return firstValueFrom(this.http.put<MediaAssetView>(`${this.base}/${id}`, { altText, title }));
  }

  replace(id: string, file: File): Promise<MediaAssetView> {
    const body = new FormData();
    body.append('file', file, file.name);
    return firstValueFrom(this.http.post<MediaAssetView>(`${this.base}/${id}/replace`, body));
  }

  delete(id: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${this.base}/${id}`));
  }

  downloadUrl(id: string): string {
    return `${this.base}/${id}/download`;
  }

  // --------------------------------------------------------- assignment

  assign(mediaId: string, targetType: TargetType, targetId: string,
        options?: { variantId?: string; usage?: string; position?: number }): Promise<string> {
    return firstValueFrom(this.http.post<{ assignmentId: string }>(`${this.base}/${mediaId}/assign`,
      { targetType, targetId, ...options })).then(r => r.assignmentId);
  }

  assignmentsFor(targetType: TargetType, targetId: string): Promise<readonly MediaAssignmentView[]> {
    return firstValueFrom(this.http.get<readonly MediaAssignmentView[]>(`${this.base}/assignments`,
      { params: { targetType, targetId } }));
  }

  unassign(assignmentId: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/assignments/${assignmentId}/unassign`, {}));
  }

  setPrimary(assignmentId: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/assignments/${assignmentId}/primary`, {}));
  }

  reorder(targetType: TargetType, targetId: string, orderedAssignmentIds: readonly string[]): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/reorder`,
      { targetType, targetId, orderedAssignmentIds }));
  }

  // ------------------------------------------------------------ configuration

  effectiveConfiguration(): Promise<MediaConfigurationView> {
    return firstValueFrom(this.http.get<MediaConfigurationView>(`${this.base}/configuration`));
  }

  updateConfiguration(update: MediaConfigurationUpdate): Promise<MediaConfigurationView> {
    return firstValueFrom(this.http.put<MediaConfigurationView>(`${this.base}/configuration`, update));
  }

  validateConfiguration(update: MediaConfigurationUpdate): Promise<ValidationResult> {
    return firstValueFrom(this.http.post<ValidationResult>(`${this.base}/configuration/validate`, update));
  }

  testConnection(): Promise<ConnectivityResult> {
    return firstValueFrom(this.http.post<ConnectivityResult>(`${this.base}/configuration/test-connection`, {}));
  }

  configurationAudit(page: number, size: number): Promise<AdminPage<AuditEntryView>> {
    return firstValueFrom(this.http.get<AdminPage<AuditEntryView>>(`${this.base}/configuration/audit`,
      { params: { page, size } }));
  }
}
