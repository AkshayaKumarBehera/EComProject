import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { ExpressOffer, PaymentView, PlaceOrderInput, PlacedOrder } from './checkout.models';

@Injectable({ providedIn: 'root' })
export class CheckoutApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/storefront/v1/orders';

  placeOrder(input: PlaceOrderInput): Promise<PlacedOrder> {
    return firstValueFrom(this.http.post<PlacedOrder>(this.base, input));
  }

  /** Whether express checkout is available to this shopper, and for which addresses. */
  expressOffer(): Promise<ExpressOffer> {
    return firstValueFrom(this.http.get<ExpressOffer>('/storefront/v1/checkout/express'));
  }

  /**
   * Places the order with the customer's default shipping and billing addresses.
   * Only the cart is sent: the server picks the addresses, so a request cannot
   * name one.
   */
  placeExpress(cartId: string): Promise<PlacedOrder> {
    return firstValueFrom(this.http.post<PlacedOrder>(
      '/storefront/v1/checkout/express/orders', { cartId }));
  }

  /**
   * Starts payment for an already-placed order.
   *
   * <p>Separate from placement so an abandoned provider checkout can be resumed
   * without creating a second order — which would double-reserve stock and give
   * the customer two invoices.
   */
  startPayment(orderNumber: string, methodType: string,
               guestToken: string | null): Promise<PaymentView> {
    return firstValueFrom(this.http.post<PaymentView>(
      `${this.base}/${orderNumber}/payment`, { methodType },
      { headers: this.guestHeaders(guestToken) }));
  }

  /** Reads back a payment already started — how an abandoned checkout resumes. */
  payment(orderNumber: string, guestToken: string | null): Promise<PaymentView> {
    return firstValueFrom(this.http.get<PaymentView>(
      `${this.base}/${orderNumber}/payment`, { headers: this.guestHeaders(guestToken) }));
  }

  order(orderNumber: string, guestToken: string | null): Promise<PlacedOrder> {
    return firstValueFrom(this.http.get<PlacedOrder>(
      `${this.base}/${orderNumber}`, { headers: this.guestHeaders(guestToken) }));
  }

  private guestHeaders(guestToken: string | null): HttpHeaders {
    return guestToken ? new HttpHeaders({ 'X-Guest-Token': guestToken }) : new HttpHeaders();
  }
}
