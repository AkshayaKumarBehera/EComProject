import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

/** Mirrors `StaffAuditQuery.AuditEntryView` — the read side of `StaffAudit`. */
export interface AuditEntryView {
  readonly id: string;
  readonly staffUserId: string | null;
  readonly staffEmail: string;
  readonly action: string;
  readonly entityType: string;
  readonly entityId: string | null;
  readonly detail: Record<string, unknown>;
  readonly createdAt: string;
}

export interface AuditSearchFilters {
  readonly entityType?: string;
  readonly entityId?: string;
  readonly action?: string;
  readonly staffEmail?: string;
  readonly from?: string;
  readonly to?: string;
}

@Injectable({ providedIn: 'root' })
export class AuditAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/audit';

  search(filters: AuditSearchFilters, page: number, size: number): Promise<AdminPage<AuditEntryView>> {
    const params: Record<string, string | number> = { page, size };
    for (const [key, value] of Object.entries(filters)) {
      if (value) params[key] = value;
    }
    return firstValueFrom(this.http.get<AdminPage<AuditEntryView>>(this.base, { params }));
  }

  entityTypes(): Promise<readonly string[]> {
    return firstValueFrom(this.http.get<readonly string[]>(`${this.base}/entity-types`));
  }

  actions(): Promise<readonly string[]> {
    return firstValueFrom(this.http.get<readonly string[]>(`${this.base}/actions`));
  }
}
