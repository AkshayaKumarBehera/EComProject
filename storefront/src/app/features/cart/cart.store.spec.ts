import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { CartStore } from './cart.store';
import { CartApi } from './cart.api';
import { Cart } from './cart.models';

/**
 * The cart store.
 *
 * <p>The property under test throughout is that no total is ever computed here:
 * the store holds whatever the server returned. A client that adds up its own
 * lines will eventually disagree with the invoice, and the customer finds out at
 * the payment screen.
 */
describe('cart store', () => {

  const cart = (overrides: Partial<Cart> = {}): Cart => ({
    id: 'cart-1', currency: 'INR', status: 'ACTIVE',
    lines: [{ entryId: 'e1', variantId: 'v1', sku: 'KURTA-M', productCode: 'KURTA-CHIK-001',
              name: 'Chikankari cotton kurta',
              imageUrl: '/media/catalog/kurta-m-grid.jpg', quantity: 2,
              unitPrice: 1299, taxAmount: 278.36, lineTotal: 2598 }],
    subtotal: 2598, discountTotal: 0, taxTotal: 278.36, deliveryCost: 0,
    codSurcharge: 0, deliveryModeCode: null, paymentMethod: null,
    grandTotal: 2598, calculated: true, ...overrides,
  });

  let api: {
    create: ReturnType<typeof vi.fn>; get: ReturnType<typeof vi.fn>;
    add: ReturnType<typeof vi.fn>; updateQuantity: ReturnType<typeof vi.fn>;
    removeEntry: ReturnType<typeof vi.fn>; setDeliveryMode: ReturnType<typeof vi.fn>;
    setPaymentMethod: ReturnType<typeof vi.fn>;
    deliveryOptions: ReturnType<typeof vi.fn>; paymentOptions: ReturnType<typeof vi.fn>;
  };

  const build = (): CartStore => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: CartApi, useValue: api },
      ],
    });
    return TestBed.inject(CartStore);
  };

  beforeEach(() => {
    localStorage.clear();
    api = {
      create: vi.fn(async () => cart({ lines: [], subtotal: 0, grandTotal: 0 })),
      get: vi.fn(async () => cart()),
      add: vi.fn(async () => cart()),
      updateQuantity: vi.fn(async () => cart()),
      removeEntry: vi.fn(async () => cart({ lines: [], subtotal: 0, grandTotal: 0 })),
      setDeliveryMode: vi.fn(async () => cart({ deliveryModeCode: 'standard', deliveryCost: 99,
                                                grandTotal: 2697 })),
      setPaymentMethod: vi.fn(async () => cart({ paymentMethod: 'COD', codSurcharge: 49,
                                                 grandTotal: 2647 })),
      deliveryOptions: vi.fn(async () => [{ code: 'standard', cost: 99, free: false,
                                            amountToFreeShipping: 401 }]),
      paymentOptions: vi.fn(async () => [{ method: 'COD', surcharge: 49, available: true,
                                           unavailableReason: null }]),
    };
  });

  it('creates a cart on first add, and reuses it after', async () => {
    const store = build();
    await store.add('v1');
    await store.add('v2');

    expect(api.create).toHaveBeenCalledTimes(1);
    expect(api.add).toHaveBeenCalledTimes(2);
  });

  it('remembers the cart across a reload', async () => {
    await build().add('v1');

    // A guest's bag belongs to the browser before it belongs to an account, and
    // losing it on refresh is the most avoidable way to lose a sale.
    const reloaded = build();
    await reloaded.restore();

    expect(api.get).toHaveBeenCalledWith('cart-1');
    expect(reloaded.itemCount()).toBe(2);
  });

  it('forgets a cart the server no longer has', async () => {
    await build().add('v1');
    api.get.mockRejectedValueOnce(new Error('gone'));

    const reloaded = build();
    await reloaded.restore();

    // An ordered or swept cart is not an error the customer can act on.
    expect(reloaded.cart()).toBeNull();
    expect(localStorage.getItem('kala.cart')).toBeNull();
  });

  it('takes every total from the server rather than computing one', async () => {
    const store = build();
    await store.add('v1');
    await store.chooseDelivery('standard');

    expect(store.cart()!.deliveryCost).toBe(99);
    expect(store.cart()!.grandTotal).toBe(2697);
  });

  it('counts units, not lines', async () => {
    const store = build();
    await store.add('v1');

    // Two of one SKU is two items in the bag badge; counting lines would show 1.
    expect(store.itemCount()).toBe(2);
  });

  it('surfaces the server reason when an action is refused', async () => {
    const store = build();
    await store.add('v1');
    api.setPaymentMethod.mockRejectedValueOnce(
      { error: { detail: 'Cash on delivery is not available above 5000' } });

    await store.choosePayment('COD');

    expect(store.error()).toBe('Cash on delivery is not available above 5000');
  });

  it('keeps the delivery options when only payment options fail', async () => {
    const store = build();
    await store.add('v1');
    api.paymentOptions.mockRejectedValueOnce(new Error('down'));

    await store.loadOptions();

    // allSettled, not all: one dead list must not blank the other.
    expect(store.deliveryOptions()).toHaveLength(1);
    expect(store.paymentOptions()).toHaveLength(0);
  });

  it('reports an empty bag as empty rather than as an error', async () => {
    const store = build();
    await store.add('v1');
    await store.remove('v1');

    expect(store.isEmpty()).toBe(true);
    expect(store.error()).toBeNull();
  });
});
