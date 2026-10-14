import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, signal } from '@angular/core';
import { describe, it, expect } from 'vitest';
import { CartPageComponent } from './cart.page';
import { CartStore } from './cart.store';
import { AuthStore } from '../user/auth.store';
import { WishlistStore } from '../wishlist/wishlist.store';
import { StoreContextService } from '../../core/store-context';
import { CheckoutStore } from '../checkout/checkout.store';
import { ExpressOffer } from '../checkout/checkout.models';

/**
 * When the bag offers "Express checkout".
 *
 * <p>The rule is the server's — the store's switch, a signed-in shopper, both
 * default addresses — so the bag shows the button exactly when the offer it was
 * given says available, and never on its own judgement.
 */
describe('cart page express checkout button', () => {

  const express = signal<ExpressOffer | null>(null);

  const page = (): CartPageComponent => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: CartStore, useValue: { cart: signal(null), deliveryOptions: signal([]) } },
        { provide: AuthStore, useValue: { isSignedIn: () => false } },
        { provide: WishlistStore, useValue: {} },
        { provide: StoreContextService, useValue: { path: (p: string) => '/' + p } },
        { provide: CheckoutStore, useValue: { express: express.asReadonly(), loadExpress: () => Promise.resolve() } },
      ],
    });
    return TestBed.createComponent(CartPageComponent).componentInstance;
  };

  const available = (c: CartPageComponent) =>
    (c as unknown as { expressAvailable(): boolean }).expressAvailable();

  const offer = (over: Partial<ExpressOffer>): ExpressOffer =>
    ({ available: true, reason: null, shipping: null, billing: null, ...over });

  it('is hidden until the server has been asked', () => {
    express.set(null);
    expect(available(page())).toBe(false);
  });

  it('is hidden when the server says no, whatever the reason', () => {
    for (const reason of ['NOT_ENABLED', 'SIGN_IN_REQUIRED', 'NO_DEFAULT_SHIPPING',
                          'NO_DEFAULT_BILLING', 'COUNTRY_MISMATCH'] as const) {
      express.set(offer({ available: false, reason }));
      expect(available(page())).toBe(false);
    }
  });

  it('is shown when the server says it is available', () => {
    express.set(offer({ available: true }));
    expect(available(page())).toBe(true);
  });
});
