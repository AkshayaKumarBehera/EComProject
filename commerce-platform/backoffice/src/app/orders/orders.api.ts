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
  readonly currency: string;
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

export interface OrderLineView {
  readonly sku: string;
  readonly productName: string;
  readonly imageUrl: string | null;
  readonly quantity: number;
  readonly unitPrice: number;
  readonly discountAmount: number;
  readonly taxAmount: number;
  readonly lineTotal: number;
}

/** Mirrors `OrderView.ConsignmentView` — one parcel, its tax position and (once shipped) its carrier/tracking. */
export interface ConsignmentView {
  readonly id: string;
  readonly code: string;
  readonly warehouseId: string;
  readonly originStateCode: string | null;
  readonly placeOfSupplyState: string | null;
  readonly taxTreatment: string | null;
  readonly invoiceNumber: string | null;
  readonly status: string;
  readonly carrier: string | null;
  readonly trackingId: string | null;
  readonly shippedAt: string | null;
  readonly deliveredAt: string | null;
}

/** Mirrors `OrderView` (sales module) — the admin detail screen's read of a single order. */
export interface OrderView {
  readonly id: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly subtotal: number;
  readonly discountTotal: number;
  readonly taxTotal: number;
  readonly deliveryCost: number;
  readonly codSurcharge: number;
  readonly grandTotal: number;
  readonly currency: string;
  readonly paymentMethod: string;
  readonly placedAt: string;
  readonly shipping: ShippingAddress;
  readonly lines: readonly OrderLineView[];
  readonly consignments: readonly ConsignmentView[];
}

/** Mirrors `PaymentView` (payment module) — the ledger for one order's payment attempt. */
export interface PaymentView {
  readonly transactionId: string;
  readonly orderId: string;
  readonly status: string;
  readonly gateway: string;
  readonly methodType: string;
  readonly currency: string;
  readonly requestedAmount: number;
  readonly capturedAmount: number;
  readonly refundedAmount: number;
  readonly gatewayReference: string | null;
}

/** Mirrors `OrderOperationsService.AdminOrderDetail` — order and payment, composed together. */
export interface AdminOrderDetail {
  readonly order: OrderView;
  readonly payment: PaymentView | null;
}

@Injectable({ providedIn: 'root' })
export class OrdersAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/orders';

  list(page: number, size: number): Promise<AdminPage<AdminOrderSummary>> {
    return firstValueFrom(this.http.get<AdminPage<AdminOrderSummary>>(this.base,
      { params: { page, size } }));
  }

  one(orderNumber: string): Promise<AdminOrderDetail> {
    return firstValueFrom(this.http.get<AdminOrderDetail>(`${this.base}/${orderNumber}`));
  }

  /** A direct refund, outside the Returns flow — ADMIN-only on the backend. */
  refund(orderNumber: string, amount: number): Promise<PaymentView> {
    return firstValueFrom(this.http.post<PaymentView>(`${this.base}/${orderNumber}/refund`, { amount }));
  }

  /** Only valid before the order is picked — the backend enforces this, not this method. */
  cancel(orderNumber: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/${orderNumber}/cancel`, {}));
  }
}
