/** Mirrors the backend's CartView. Every money field is server-computed. */
export interface CartLine {
  readonly entryId: string;
  readonly variantId: string;
  readonly sku: string;
  /** The style code a product page's route expects — never the variant SKU
   * above, which a colourway suffix makes a different string entirely. Null
   * only for a variant the catalogue can no longer find. */
  readonly productCode: string | null;
  /** Null only for a variant the catalogue can no longer find — the SKU still prints. */
  readonly name: string | null;
  /** Null when the style has no gallery image yet, not when the request failed. */
  readonly imageUrl: string | null;
  readonly quantity: number;
  readonly unitPrice: number;
  readonly taxAmount: number;
  readonly lineTotal: number;
}

export interface Cart {
  readonly id: string;
  readonly currency: string;
  readonly status: string;
  readonly lines: readonly CartLine[];
  readonly subtotal: number;
  readonly discountTotal: number;
  readonly taxTotal: number;
  readonly deliveryCost: number;
  readonly codSurcharge: number;
  readonly deliveryModeCode: string | null;
  readonly paymentMethod: string | null;
  readonly grandTotal: number;
  readonly calculated: boolean;
}

export interface DeliveryOption {
  readonly code: string;
  readonly cost: number;
  readonly free: boolean;
  /** How much more to spend for free delivery; null when already free. */
  readonly amountToFreeShipping: number | null;
  /** What this mode charges before any threshold — the struck-through "was". */
  readonly baseCost: number;
  readonly leadTimeDays: number;
  /** ISO date, computed on the server clock so a wrong device clock cannot move it. */
  readonly estimatedDelivery: string;
}

export interface PaymentMethodOption {
  readonly method: string;
  readonly surcharge: number;
  readonly available: boolean;
  readonly unavailableReason: string | null;
}
