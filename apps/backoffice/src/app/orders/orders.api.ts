import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

export interface AdminOrderSummary {
  readonly id: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly customerId: string | null;
  readonly guestEmail: string | null;
  readonly grandTotal: number;
  readonly placedAt: string;
}

@Injectable({ providedIn: 'root' })
export class OrdersAdminApi {

  private readonly http = inject(HttpClient);

  list(page: number, size: number): Promise<AdminPage<AdminOrderSummary>> {
    return firstValueFrom(this.http.get<AdminPage<AdminOrderSummary>>('/admin/v1/orders',
      { params: { page, size } }));
  }
}
