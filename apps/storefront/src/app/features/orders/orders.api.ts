import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors the backend's OrderSummary. */
export interface OrderSummary {
  readonly id: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly grandTotal: number;
  readonly placedAt: string;
}

export interface ShippingAddress {
  readonly recipientName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2: string | null;
  readonly city: string;
  readonly state: string;
  readonly postalCode: string;
}

export interface OrderLine {
  readonly sku: string;
  readonly productName: string;
  readonly imageUrl: string | null;
  readonly quantity: number;
  readonly unitPrice: number;
  readonly discountAmount: number;
  readonly taxAmount: number;
  readonly lineTotal: number;
}

export interface Consignment {
  readonly id: string;
  readonly code: string;
  readonly invoiceNumber: string | null;
  readonly status: string;
}

/** Mirrors the backend's OrderView — the full detail behind one order. */
export interface OrderDetail {
  readonly id: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly subtotal: number;
  readonly discountTotal: number;
  readonly taxTotal: number;
  readonly deliveryCost: number;
  readonly codSurcharge: number;
  readonly grandTotal: number;
  readonly paymentMethod: string;
  readonly placedAt: string;
  readonly shipping: ShippingAddress;
  readonly lines: readonly OrderLine[];
  readonly consignments: readonly Consignment[];
}

/**
 * Order history and detail.
 *
 * <p>Separate from `features/user` because it mirrors a separate backend module:
 * orders live in `sales`, not `user`. The account page links to it rather than
 * owning it, so a later orders page with tracking and returns grows here without
 * touching the profile.
 */
@Injectable({ providedIn: 'root' })
export class OrdersApi {

  private readonly http = inject(HttpClient);

  history(): Promise<OrderSummary[]> {
    return firstValueFrom(this.http.get<OrderSummary[]>('/storefront/v1/orders'));
  }

  byNumber(orderNumber: string): Promise<OrderDetail> {
    return firstValueFrom(this.http.get<OrderDetail>(`/storefront/v1/orders/${orderNumber}`));
  }
}
