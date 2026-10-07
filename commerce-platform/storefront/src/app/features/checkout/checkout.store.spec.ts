import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { CheckoutStore } from './checkout.store';
import { CheckoutApi } from './checkout.api';
import { CartStore } from '../cart/cart.store';
import { Cart } from '../cart/cart.models';
import { PlacedOrder, PaymentView, ShippingAddress, ExpressOffer } from './checkout.models';

/**
 * Checkout ordering.
 *
 * <p>The property under test is when the order is placed. Placement reserves
 * stock and burns an invoice number, so doing it a step early — or twice —
 * costs real money in a way nothing on screen would reveal.
 */
describe('checkout store', () => {

  const address: ShippingAddress = {
    recipientName: 'Ananya Sen', phone: '9800000001',
    line1: '12 Park Street', line2: null, city: 'Kolkata',
    shipStateCode: '19', postalCode: '700016', guestEmail: 'guest@example.com',
    shipCountry: 'IN', shipRegion: null,
  };

  const cart = (overrides: Partial<Cart> = {}): Cart => ({
    id: 'cart-1', currency: 'INR', status: 'ACTIVE', lines: [],
    subtotal: 1299, discountTotal: 0, taxTotal: 139.18, deliveryCost: 0,
    codSurcharge: 0, deliveryModeCode: 'standard', paymentMethod: null,
    grandTotal: 1299, calculated: true, ...overrides,
  });

  const order: PlacedOrder = {
    id: 'o-1', orderNumber: 'ORD-1001', status: 'PLACED',
    subtotal: 1299, taxTotal: 139.18, grandTotal: 1299,
    guestLookupToken: 'tok-1', consignments: [],
  };

  const payment: PaymentView = {
    transactionId: 't-1', orderId: 'o-1', status: 'AUTHORIZED', gateway: 'stub',
    methodType: 'UPI', requestedAmount: 1299, gatewayReference: 'auth_1',
    gatewayParameters: {},
  };

  /** What the server says express checkout would do: both default addresses, found. */
  const offer = (over: Partial<ExpressOffer> = {}): ExpressOffer => ({
    available: true, reason: null,
    shipping: { recipientName: 'Ananya Sen', phone: '9800000001', line1: '12 Park Street',
                line2: null, city: 'Kolkata', state: 'West Bengal', postalCode: '700016', country: 'IN' },
    billing: { recipientName: 'Ananya Sen', phone: '9800000001', line1: '88 Marine Drive',
               line2: null, city: 'Mumbai', state: 'Maharashtra', postalCode: '400020', country: 'IN' },
    ...over,
  });

  let api: {
    placeOrder: ReturnType<typeof vi.fn>; startPayment: ReturnType<typeof vi.fn>;
    order: ReturnType<typeof vi.fn>; payment: ReturnType<typeof vi.fn>;
    expressOffer: ReturnType<typeof vi.fn>; placeExpress: ReturnType<typeof vi.fn>;
  };
  let cartStore: { cart: () => Cart | null; choosePayment: ReturnType<typeof vi.fn> };

  const build = (): CheckoutStore => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: CheckoutApi, useValue: api },
        { provide: CartStore, useValue: cartStore },
      ],
    });
    // Deliberately does NOT reset: a fresh store over surviving storage is
    // exactly what a returning customer gets, and is what `resume` reads.
    return TestBed.inject(CheckoutStore);
  };

  beforeEach(() => {
    localStorage.clear();
    api = {
      placeOrder: vi.fn().mockResolvedValue(order),
      startPayment: vi.fn().mockResolvedValue(payment),
      order: vi.fn().mockResolvedValue(order),
      payment: vi.fn().mockResolvedValue(payment),
      expressOffer: vi.fn().mockResolvedValue(offer()),
      placeExpress: vi.fn().mockResolvedValue(order),
    };
    let current = cart();
    cartStore = {
      cart: () => current,
      choosePayment: vi.fn().mockImplementation((method: string) => {
        current = method === 'COD'
          ? cart({ paymentMethod: 'COD', codSurcharge: 49, grandTotal: 1348 })
          : cart({ paymentMethod: 'PREPAID' });
        return Promise.resolve(true);
      }),
    };
  });

  it('does not place an order when the address is accepted', () => {
    const store = build();
    store.useAddress(address);

    expect(store.step()).toBe('payment');
    // The whole point of the two-step split: cash on delivery adds a surcharge,
    // so an order placed here would already carry the wrong total and the wrong
    // invoice.
    expect(api.placeOrder).not.toHaveBeenCalled();
  });

  it('places the order only when the customer pays', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('UPI');
    await store.payNow();

    expect(api.placeOrder).toHaveBeenCalledTimes(1);
    expect(api.startPayment).toHaveBeenCalledWith('ORD-1001', 'UPI', 'tok-1');
    expect(store.step()).toBe('placed');
  });

  it('charges the COD total, not the prepaid one', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('COD');

    expect(cartStore.choosePayment).toHaveBeenCalledWith('COD');
    // A total that moved must be said out loud rather than quietly charged.
    expect(store.notice()).toContain('changed');
  });

  it('says nothing when the total did not move', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('UPI');

    expect(store.notice()).toBeNull();
  });

  it('sends only the prepaid/COD distinction to the server', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('NETBANKING');

    // A UPI cart and a card cart cost the same; only COD changes the money, so
    // only that distinction is worth a re-price.
    expect(cartStore.choosePayment).toHaveBeenCalledWith('PREPAID');
  });

  it('retries payment against the order it already placed', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('UPI');

    api.startPayment.mockRejectedValueOnce({ error: { code: 'payment.declined' } });
    await store.payNow();
    expect(store.step()).toBe('payment');

    await store.payNow();

    // Two payment attempts, one order. A second order would reserve the stock
    // twice and issue two GST invoices for one purchase.
    expect(api.placeOrder).toHaveBeenCalledTimes(1);
    expect(api.startPayment).toHaveBeenCalledTimes(2);
  });

  it('resumes an unpaid order at the payment step', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('UPI');
    api.startPayment.mockRejectedValueOnce({ error: { code: 'payment.declined' } });
    await store.payNow();

    const returning = build();
    api.payment.mockResolvedValue({ ...payment, status: 'PENDING' });
    await returning.resume();

    expect(returning.step()).toBe('payment');
    expect(returning.order()?.orderNumber).toBe('ORD-1001');
    expect(api.placeOrder).toHaveBeenCalledTimes(1);
  });

  it('starts over when the stored order cannot be read back', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('UPI');
    api.startPayment.mockRejectedValueOnce({ error: {} });
    await store.payNow();

    const returning = build();
    api.order.mockRejectedValue({ status: 404 });
    await returning.resume();

    // Better an empty checkout than one stuck on an order the customer has no
    // claim to.
    expect(returning.order()).toBeNull();
    expect(localStorage.getItem('kala.checkout.pending')).toBeNull();
  });

  it('explains a sold-out failure in terms the customer can act on', async () => {
    const store = build();
    store.useAddress(address);
    await store.chooseMethod('UPI');
    api.placeOrder.mockRejectedValueOnce({ error: { code: 'order.out_of_stock' } });

    await store.payNow();

    expect(store.error()).toContain('sold out');
    expect(store.error()).not.toContain('order.out_of_stock');
  });

  // ------------------------------------------------------------------ express

  describe('express checkout', () => {

    it('is not in use until the shopper chooses it', async () => {
      const store = build();
      await store.loadExpress();

      expect(store.express()?.available).toBe(true);
      expect(store.expressActive()).toBe(false);
      expect(store.step()).toBe('address');
    });

    it('skips the address step, showing the defaults it will use', async () => {
      const store = build();
      await store.loadExpress();

      expect(store.useExpress()).toBe(true);

      expect(store.step()).toBe('payment');
      expect(store.expressActive()).toBe(true);
      expect(store.address()?.line1).toBe('12 Park Street');
      expect(store.billing()?.line1).toBe('88 Marine Drive');
      expect(api.placeOrder).not.toHaveBeenCalled();
      expect(api.placeExpress).not.toHaveBeenCalled();   // nothing is placed by choosing it
    });

    it('refuses to start when the server did not offer it', async () => {
      api.expressOffer.mockResolvedValue(offer({ available: false, reason: 'NO_DEFAULT_BILLING', billing: null }));
      const store = build();
      await store.loadExpress();

      expect(store.useExpress()).toBe(false);
      expect(store.step()).toBe('address');
      expect(store.expressActive()).toBe(false);
    });

    it('is simply not offered if the server cannot be asked', async () => {
      api.expressOffer.mockRejectedValue({ status: 500 });
      const store = build();
      await store.loadExpress();

      expect(store.express()).toBeNull();
      expect(store.useExpress()).toBe(false);
    });

    it('places the order with only the cart: the browser sends no address', async () => {
      const store = build();
      await store.loadExpress();
      store.useExpress();
      await store.chooseMethod('UPI');
      await store.payNow();

      expect(api.placeExpress).toHaveBeenCalledWith('cart-1');
      expect(api.placeOrder).not.toHaveBeenCalled();
      expect(api.startPayment).toHaveBeenCalledWith('ORD-1001', 'UPI', 'tok-1');
      expect(store.step()).toBe('placed');
    });

    it('does not remember the express address across a reload', async () => {
      const store = build();
      await store.loadExpress();
      store.useExpress();

      expect(localStorage.getItem('kala.checkout.address')).toBeNull();
    });

    it('"Change" returns to the address step and leaves express mode', async () => {
      const store = build();
      await store.loadExpress();
      store.useExpress();

      store.backToAddress();

      expect(store.step()).toBe('address');
      expect(store.expressActive()).toBe(false);
      expect(store.billing()).toBeNull();
    });

    it('a typed address afterwards is placed the ordinary way', async () => {
      const store = build();
      await store.loadExpress();
      store.useExpress();
      store.backToAddress();
      store.useAddress(address);
      await store.chooseMethod('UPI');
      await store.payNow();

      expect(api.placeOrder).toHaveBeenCalledTimes(1);
      expect(api.placeExpress).not.toHaveBeenCalled();
    });

    it('falls back to the address step, with a reason, if express stops being possible', async () => {
      const store = build();
      await store.loadExpress();
      store.useExpress();
      await store.chooseMethod('UPI');
      api.placeExpress.mockRejectedValueOnce({ error: { code: 'express.unavailable' } });

      expect(await store.payNow()).toBe(false);

      // A default address changed between the offer and the order: the ordinary
      // step can always proceed, so the customer is not left stranded.
      expect(store.step()).toBe('address');
      expect(store.expressActive()).toBe(false);
      expect(store.express()).toBeNull();
      expect(store.error()).toContain('Express checkout is not available');
      expect(store.error()).not.toContain('express.unavailable');
    });

    it('stays on payment for a failure that is not about express', async () => {
      const store = build();
      await store.loadExpress();
      store.useExpress();
      await store.chooseMethod('UPI');
      api.placeExpress.mockRejectedValueOnce({ error: { code: 'order.out_of_stock' } });

      await store.payNow();

      expect(store.step()).toBe('payment');
      expect(store.expressActive()).toBe(true);
      expect(store.error()).toContain('sold out');
    });
  });
});
