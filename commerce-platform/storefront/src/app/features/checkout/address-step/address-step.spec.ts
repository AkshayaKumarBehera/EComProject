import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, signal } from '@angular/core';
import { describe, it, expect, vi } from 'vitest';
import { AddressStepComponent } from './address-step';
import { AuthStore } from '../../user/auth.store';
import { UserApi } from '../../user/user.api';
import { CommerceContextService } from '../../../core/commerce-context';
import { RegionsService } from '../../../core/regions';
import { ShippingAddress, ExpressOffer } from '../checkout.models';

/**
 * The address form follows the shop's country.
 *
 * <p>The property under test is that an order abroad carries its own country
 * and no Indian GST state — a France cart once became an order with a Kolkata
 * address because the only form there was the Indian one.
 */
describe('address step', () => {

  const US_STATES = [{ code: 'NY', name: 'New York' }, { code: 'OR', name: 'Oregon' }];
  let users: { addresses: ReturnType<typeof vi.fn>; addAddress: ReturnType<typeof vi.fn>;
               setDefaultShipping: ReturnType<typeof vi.fn> };

  const render = (country: string | null, signedIn = false) => {
    users = { addresses: vi.fn().mockResolvedValue([]),
              addAddress: vi.fn().mockResolvedValue({ id: 'a-1' }),
              setDefaultShipping: vi.fn().mockResolvedValue(undefined) };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [AddressStepComponent],
      providers: [
        provideZonelessChangeDetection(),
        { provide: AuthStore, useValue: { isSignedIn: signal(signedIn) } },
        { provide: UserApi, useValue: users },
        { provide: CommerceContextService, useValue: { country: signal(country) } },
        { provide: RegionsService, useValue: { regionsOf: vi.fn((c: string) =>
            Promise.resolve(c === 'US' ? US_STATES : [])) } },
      ],
    });
    const fixture = TestBed.createComponent(AddressStepComponent);
    fixture.detectChanges();
    const emitted: ShippingAddress[] = [];
    fixture.componentInstance.confirmed.subscribe(a => emitted.push(a));
    return { el: fixture.nativeElement as HTMLElement, emitted, fixture };
  };

  const fill = (el: HTMLElement, values: Record<string, string>) => {
    for (const [name, value] of Object.entries(values)) {
      const input = el.querySelector(`[name="${name}"]`) as HTMLInputElement | HTMLSelectElement;
      input.value = value;
    }
  };

  it('asks an Indian customer for a PIN and a GST state', () => {
    const { el } = render('IN');
    expect(el.querySelector('#shipStateCode')).not.toBeNull();
    expect(el.querySelector('#shipRegion')).toBeNull();
    expect(el.textContent).toContain('PIN code');
    expect(el.textContent).not.toContain('Delivering to');
  });

  it('treats a site with no market resolved as India', () => {
    const { el } = render(null);
    expect(el.querySelector('#shipStateCode')).not.toBeNull();
  });

  it('gives France its own postcode and no GST state', () => {
    const { el } = render('FR');
    expect(el.querySelector('#shipStateCode')).toBeNull();
    expect(el.textContent).toContain('Delivering to France');
    const postcode = el.querySelector('#postalCode') as HTMLInputElement;
    expect(postcode.getAttribute('pattern')).toBe('[0-9]{5}');
    expect(el.textContent).toContain('Code postal');
  });

  it('sends a French address as French, with no state code', async () => {
    const { el, emitted } = render('FR');
    fill(el, { phone: '+33 1 23 45 67 89', email: 'a@example.com', firstName: 'Claire',
               line1: '8 rue de Rivoli', city: 'Paris', postalCode: '75004' });
    el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await new Promise(r => setTimeout(r, 0));

    expect(emitted).toHaveLength(1);
    expect(emitted[0]).toMatchObject({ shipCountry: 'FR', shipStateCode: null,
                                       postalCode: '75004', shipRegion: null });
  });

  it('offers the US states as a list, required', async () => {
    const { el, fixture } = render('US');
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    const region = el.querySelector('#shipRegion') as HTMLSelectElement;
    expect(region.tagName).toBe('SELECT');
    expect(region.required).toBe(true);
    expect([...region.options].map(o => o.value)).toEqual(['', 'NY', 'OR']);
    expect(el.textContent).toContain('ZIP code');
  });

  it('saves an address abroad to the book, with its country and state', async () => {
    const { el, fixture, emitted } = render('US', true);
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
    fill(el, { phone: '+1 212 555 0100', firstName: 'Sam', line1: '1 Main St',
               city: 'New York', postalCode: '10001', shipRegion: 'NY' });
    el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await new Promise(r => setTimeout(r, 0));

    expect(users.addAddress).toHaveBeenCalledWith(expect.objectContaining(
      { country: 'US', state: 'NY', postalCode: '10001' }));
    expect(emitted[0]).toMatchObject({ shipCountry: 'US', shipRegion: 'NY', shipStateCode: null });
  });

  it('does not require a postcode in the UAE, which has none', () => {
    const { el } = render('AE');
    expect((el.querySelector('#postalCode') as HTMLInputElement).required).toBe(false);
  });

  // ------------------------------------------------------------------ express

  describe('express checkout card', () => {

    const offer = (over: Partial<ExpressOffer> = {}): ExpressOffer => ({
      available: true, reason: null,
      shipping: { recipientName: 'Ananya Sen', phone: '9800000001', line1: '12 Park Street',
                  line2: null, city: 'Kolkata', state: 'West Bengal', postalCode: '700016', country: 'IN' },
      billing: { recipientName: 'Ananya Sen', phone: '9800000001', line1: '88 Marine Drive',
                 line2: null, city: 'Mumbai', state: 'Maharashtra', postalCode: '400020', country: 'IN' },
      ...over,
    });

    const show = async (expressOffer: ExpressOffer | null) => {
      const r = render('IN');
      r.fixture.componentRef.setInput('expressOffer', expressOffer);
      r.fixture.detectChanges();
      await r.fixture.whenStable();
      r.fixture.detectChanges();
      let chosen = 0;
      r.fixture.componentInstance.expressChosen.subscribe(() => chosen++);
      return { ...r, text: r.el.textContent ?? '', chosen: () => chosen };
    };

    it('offers both default addresses, and the ordinary form stays below it', async () => {
      const { text, el } = await show(offer());

      expect(text).toContain('Express checkout');
      expect(text).toContain('12 Park Street');
      expect(text).toContain('88 Marine Drive');
      expect(text).toContain('Deliver to');
      expect(text).toContain('Bill to');
      expect(el.querySelector('form')).not.toBeNull();
    });

    it('chooses express when the button is pressed, sending nothing', async () => {
      const { el, chosen, emitted } = await show(offer());

      (el.querySelector('.express button') as HTMLButtonElement).click();

      expect(chosen()).toBe(1);
      expect(emitted).toHaveLength(0);   // no address leaves this step
    });

    it('shows no card when it is not available, and no hint for reasons the shopper cannot fix', async () => {
      for (const reason of ['NOT_ENABLED', 'SIGN_IN_REQUIRED'] as const) {
        const { el, text } = await show(offer({ available: false, reason, shipping: null, billing: null }));
        expect(el.querySelector('.express')).toBeNull();
        expect(el.querySelector('.express-hint')).toBeNull();
        expect(text).not.toContain('express checkout');
      }
    });

    it('says how to get express checkout when a default address is missing', async () => {
      const noBilling = await show(offer({ available: false, reason: 'NO_DEFAULT_BILLING', billing: null }));
      expect(noBilling.el.querySelector('.express')).toBeNull();
      expect(noBilling.text).toContain('Set a default billing address in your account');

      const noShipping = await show(offer({ available: false, reason: 'NO_DEFAULT_SHIPPING', shipping: null }));
      expect(noShipping.text).toContain('default shipping and billing address');
    });

    it('explains a country mismatch rather than offering an address it cannot use', async () => {
      const { el, text } = await show(offer({ available: false, reason: 'COUNTRY_MISMATCH' }));

      expect(el.querySelector('.express')).toBeNull();
      expect(text).toContain('different country');
    });

    it('is simply absent while the server has not been asked', async () => {
      const { el } = await show(null);

      expect(el.querySelector('.express')).toBeNull();
      expect(el.querySelector('.express-hint')).toBeNull();
    });
  });
});
