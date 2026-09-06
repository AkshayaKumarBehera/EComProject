import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Cart, DeliveryOption, PaymentMethodOption } from './cart.models';

/**
 * Cart endpoints.
 *
 * <p>Every mutation returns the whole recalculated cart, so the client never
 * computes a total. That is deliberate on the server side — a client that can
 * post a price can post any price — and mirroring it here means there is no
 * local arithmetic to drift out of step.
 */
@Injectable({ providedIn: 'root' })
export class CartApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/storefront/v1/carts';

  create(): Promise<Cart> {
    return firstValueFrom(this.http.post<Cart>(this.base, {}));
  }

  get(cartId: string): Promise<Cart> {
    return firstValueFrom(this.http.get<Cart>(`${this.base}/${cartId}`));
  }

  add(cartId: string, variantId: string, quantity: number): Promise<Cart> {
    return firstValueFrom(
      this.http.post<Cart>(`${this.base}/${cartId}/entries`, { variantId, quantity }));
  }

  updateQuantity(cartId: string, variantId: string, quantity: number): Promise<Cart> {
    return firstValueFrom(
      this.http.put<Cart>(`${this.base}/${cartId}/entries/${variantId}`, { quantity }));
  }

  removeEntry(cartId: string, variantId: string): Promise<Cart> {
    return firstValueFrom(this.http.delete<Cart>(`${this.base}/${cartId}/entries/${variantId}`));
  }

  setDeliveryMode(cartId: string, deliveryModeCode: string): Promise<Cart> {
    return firstValueFrom(
      this.http.put<Cart>(`${this.base}/${cartId}/delivery-mode`, { deliveryModeCode }));
  }

  setPaymentMethod(cartId: string, paymentMethod: string): Promise<Cart> {
    return firstValueFrom(
      this.http.put<Cart>(`${this.base}/${cartId}/payment-method`, { paymentMethod }));
  }

  deliveryOptions(cartId: string): Promise<DeliveryOption[]> {
    return firstValueFrom(
      this.http.get<DeliveryOption[]>(`${this.base}/${cartId}/delivery-options`));
  }

  paymentOptions(cartId: string): Promise<PaymentMethodOption[]> {
    return firstValueFrom(
      this.http.get<PaymentMethodOption[]>(`${this.base}/${cartId}/payment-options`));
  }
}
