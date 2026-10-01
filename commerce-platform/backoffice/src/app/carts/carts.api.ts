import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

/** Mirrors `CartDirectory.AbandonedCartRow` — a cart left inactive without being converted, cleared or merged. */
export interface AbandonedCartRow {
  readonly id: string;
  readonly storeId: string;
  readonly customerId: string | null;
  readonly guestEmail: string | null;
  readonly grandTotal: number;
  readonly currency: string;
  readonly itemCount: number;
  readonly updatedAt: string;
}

@Injectable({ providedIn: 'root' })
export class CartsAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/carts';

  /** Read-only — see `CartDirectory.abandoned`'s own note on scope. */
  abandoned(hours: number, page: number, size: number): Promise<AdminPage<AbandonedCartRow>> {
    return firstValueFrom(this.http.get<AdminPage<AbandonedCartRow>>(`${this.base}/abandoned`,
      { params: { hours, page, size } }));
  }
}
