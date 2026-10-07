/** Where the parcel goes. Collected in step one, sent with the order in step two. */
export interface ShippingAddress {
  readonly recipientName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2: string | null;
  readonly city: string;
  /**
   * Two-digit GST state code — half of the intra/inter-state tax determination.
   * Indian addresses only; null elsewhere.
   */
  readonly shipStateCode: string | null;
  readonly postalCode: string;
  readonly guestEmail: string | null;
  /**
   * ISO country code. Must be the country the shop is set to: the cart was
   * priced, taxed and quoted delivery for it, and the server refuses any other.
   */
  readonly shipCountry: string;
  /** State, province or emirate outside India. */
  readonly shipRegion: string | null;
}

/** Mirrors the backend's PlaceOrder request body: an address plus the cart. */
export type PlaceOrderInput = ShippingAddress & { readonly cartId: string };

/** An address as express checkout shows it for confirmation. */
export interface ExpressAddress {
  readonly recipientName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2: string | null;
  readonly city: string;
  /** State, province or emirate; the printed name. */
  readonly state: string;
  readonly postalCode: string;
  readonly country: string;
}

/** Why express checkout is not offered. The first two need no explanation to the shopper. */
export type ExpressReason =
  'NOT_ENABLED' | 'SIGN_IN_REQUIRED' | 'NO_DEFAULT_SHIPPING' | 'NO_DEFAULT_BILLING' | 'COUNTRY_MISMATCH';

/**
 * What express checkout would do for this shopper, from
 * `GET /storefront/v1/checkout/express`.
 *
 * <p>The server chose both addresses from the customer's own address book; the
 * browser only shows them and never sends one back.
 */
export interface ExpressOffer {
  readonly available: boolean;
  readonly reason: ExpressReason | null;
  readonly shipping: ExpressAddress | null;
  readonly billing: ExpressAddress | null;
}

export interface ConsignmentView {
  readonly id: string;
  readonly code: string;
  readonly originStateCode: string | null;
  readonly placeOfSupplyState: string | null;
  readonly taxTreatment: string | null;
  readonly invoiceNumber: string | null;
  readonly status: string;
}

export interface PlacedOrder {
  readonly id: string;
  readonly orderNumber: string;
  readonly status: string;
  readonly subtotal: number;
  readonly taxTotal: number;
  readonly grandTotal: number;
  /** Returned once, only for a guest — the sole way to retrieve the order later. */
  readonly guestLookupToken: string | null;
  readonly consignments: readonly ConsignmentView[];
}

export interface PaymentView {
  readonly transactionId: string;
  readonly orderId: string;
  readonly status: string;
  readonly gateway: string;
  readonly methodType: string;
  readonly requestedAmount: number;
  readonly gatewayReference: string | null;
  /** Publishable values the browser needs — for Razorpay, the order id and key id. */
  readonly gatewayParameters: Record<string, string>;
}

/** The GST states a customer can pick from. Codes are statutory, not ours. */
export const INDIAN_STATES: readonly { code: string; name: string }[] = [
  { code: '37', name: 'Andhra Pradesh' }, { code: '18', name: 'Assam' },
  { code: '10', name: 'Bihar' }, { code: '04', name: 'Chandigarh' },
  { code: '22', name: 'Chhattisgarh' }, { code: '07', name: 'Delhi' },
  { code: '30', name: 'Goa' }, { code: '24', name: 'Gujarat' },
  { code: '06', name: 'Haryana' }, { code: '02', name: 'Himachal Pradesh' },
  { code: '20', name: 'Jharkhand' }, { code: '29', name: 'Karnataka' },
  { code: '32', name: 'Kerala' }, { code: '23', name: 'Madhya Pradesh' },
  { code: '27', name: 'Maharashtra' }, { code: '21', name: 'Odisha' },
  { code: '34', name: 'Puducherry' }, { code: '03', name: 'Punjab' },
  { code: '08', name: 'Rajasthan' }, { code: '33', name: 'Tamil Nadu' },
  { code: '36', name: 'Telangana' }, { code: '09', name: 'Uttar Pradesh' },
  { code: '05', name: 'Uttarakhand' }, { code: '19', name: 'West Bengal' },
];
