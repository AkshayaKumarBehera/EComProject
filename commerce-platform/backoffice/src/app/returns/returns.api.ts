import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

export interface AdminReturnSummary {
  readonly id: string;
  readonly code: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly customerId: string | null;
  readonly createdAt: string;
}

export interface ReturnLine {
  readonly id: string;
  readonly orderEntryId: string;
  readonly sku: string | null;
  readonly productName: string | null;
  readonly quantity: number;
  readonly refundAmount: number | null;
  readonly qcOutcome: string | null;
  readonly restocked: boolean;
}

export interface ReturnView {
  readonly id: string;
  readonly code: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly reason: string;
  readonly refundDestination: string;
  readonly refundTotal: number | null;
  readonly currency: string;
  readonly creditNoteNumber: string | null;
  readonly refundedAt: string | null;
  readonly lines: readonly ReturnLine[];
}

export interface InspectionResult {
  readonly returnEntryId: string;
  readonly passed: boolean;
  readonly note?: string;
}

@Injectable({ providedIn: 'root' })
export class ReturnsAdminApi {

  private readonly http = inject(HttpClient);

  list(page: number, size: number): Promise<AdminPage<AdminReturnSummary>> {
    return firstValueFrom(this.http.get<AdminPage<AdminReturnSummary>>('/admin/v1/returns',
      { params: { page, size } }));
  }

  one(code: string): Promise<ReturnView> {
    return firstValueFrom(this.http.get<ReturnView>(`/admin/v1/returns/${code}`));
  }

  approve(code: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/approve`, {}));
  }

  reject(code: string, reason: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/reject`, { reason }));
  }

  schedulePickup(code: string, carrier: string, trackingId: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/pickup`,
      { carrier, trackingId }));
  }

  markInTransit(code: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/in-transit`, {}));
  }

  markReceived(code: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/received`, {}));
  }

  inspect(code: string, results: readonly InspectionResult[], note?: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/inspect`,
      { results, note }));
  }

  refund(code: string): Promise<ReturnView> {
    return firstValueFrom(this.http.post<ReturnView>(`/admin/v1/returns/${code}/refund`, {}));
  }
}
