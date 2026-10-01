import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

/** Mirrors `CustomerAdminService.CustomerSummary`. */
export interface CustomerSummary {
  readonly id: string;
  readonly email: string;
  readonly phone: string | null;
  readonly firstName: string | null;
  readonly lastName: string | null;
  readonly status: string;
  readonly lastLoginAt: string | null;
}

/** Mirrors `CustomerProfile` (user module). */
export interface CustomerProfile {
  readonly id: string;
  readonly email: string;
  readonly phone: string | null;
  readonly firstName: string | null;
  readonly lastName: string | null;
  readonly phoneVerified: boolean;
  readonly emailVerified: boolean;
  readonly hasPassword: boolean;
  readonly preferredLocale: string | null;
}

/** Mirrors `AddressView` (user module). */
export interface AddressView {
  readonly id: string;
  readonly label: string | null;
  readonly recipientName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2: string | null;
  readonly landmark: string | null;
  readonly city: string;
  readonly state: string;
  readonly postalCode: string;
  readonly country: string;
  readonly defaultShipping: boolean;
  readonly defaultBilling: boolean;
}

export interface CustomerGroup {
  readonly code: string;
  readonly name: string;
}

/** Mirrors `OrderQueryService.OrderSummary`. */
export interface OrderSummary {
  readonly id: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly grandTotal: number;
  readonly placedAt: string;
  readonly currency: string;
}

/** Mirrors `CustomerOperationsService.CustomerDetail` — everything composed onto one screen. */
export interface CustomerDetail {
  readonly summary: CustomerSummary;
  readonly profile: CustomerProfile;
  readonly addresses: readonly AddressView[];
  readonly groups: readonly CustomerGroup[];
  readonly orders: readonly OrderSummary[];
}

@Injectable({ providedIn: 'root' })
export class CustomersAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/customers';

  list(page: number, size: number, q?: string): Promise<AdminPage<CustomerSummary>> {
    return firstValueFrom(this.http.get<AdminPage<CustomerSummary>>(this.base,
      { params: q ? { page, size, q } : { page, size } }));
  }

  one(id: string): Promise<CustomerDetail> {
    return firstValueFrom(this.http.get<CustomerDetail>(`${this.base}/${id}`));
  }

  disable(id: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${id}/disable`, {}));
  }

  enable(id: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${id}/enable`, {}));
  }

  /** PII-scrub, not a delete — ADMIN-only on the backend. */
  close(id: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${id}/close`, {}));
  }
}
