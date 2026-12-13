import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Cart, DeliveryOption, PaymentMethodOption } from './cart.models';
import { GraphQlClient } from '../../core/graphql.client';

/** Every field the cart and mini-bag render, returned by each cart operation. */
const CART_FIELDS = `
  id currency status calculated
  lines { entryId variantId sku productCode name imageUrl quantity unitPrice taxAmount lineTotal }
  subtotal discountTotal taxTotal deliveryCost codSurcharge grandTotal deliveryModeCode paymentMethod`;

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
  private readonly graphql = inject(GraphQlClient);
  private readonly base = '/storefront/v1/carts';

  // Cart contents go through GraphQL. Choosing delivery and payment stays on
  // REST below: checkout is deliberately absent from the GraphQL API, which
  // AI agents also use, so only a person's own session can complete it.

  async create(): Promise<Cart> {
    return (await this.graphql.request<{ createCart: Cart }>(
      `mutation { createCart { ${CART_FIELDS} } }`)).createCart;
  }

  async get(cartId: string): Promise<Cart> {
    const { cart } = await this.graphql.request<{ cart: Cart | null }>(
      `query Cart($id: ID!) { cart(id: $id) { ${CART_FIELDS} } }`, { id: cartId });
    if (!cart) throw new Error(`Cart ${cartId} not found`);
    return cart;
  }

  async add(cartId: string, variantId: string, quantity: number): Promise<Cart> {
    return (await this.graphql.request<{ addToCart: Cart }>(
      `mutation Add($cartId: ID!, $variantId: ID!, $quantity: Int!) {
         addToCart(cartId: $cartId, variantId: $variantId, quantity: $quantity) { ${CART_FIELDS} }
       }`, { cartId, variantId, quantity })).addToCart;
  }

  async updateQuantity(cartId: string, variantId: string, quantity: number): Promise<Cart> {
    return (await this.graphql.request<{ updateCartQuantity: Cart }>(
      `mutation Update($cartId: ID!, $variantId: ID!, $quantity: Int!) {
         updateCartQuantity(cartId: $cartId, variantId: $variantId, quantity: $quantity) { ${CART_FIELDS} }
       }`, { cartId, variantId, quantity })).updateCartQuantity;
  }

  async removeEntry(cartId: string, variantId: string): Promise<Cart> {
    return (await this.graphql.request<{ removeFromCart: Cart }>(
      `mutation Remove($cartId: ID!, $variantId: ID!) {
         removeFromCart(cartId: $cartId, variantId: $variantId) { ${CART_FIELDS} }
       }`, { cartId, variantId })).removeFromCart;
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
