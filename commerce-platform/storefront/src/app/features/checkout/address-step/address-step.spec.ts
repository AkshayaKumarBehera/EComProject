import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, signal } from '@angular/core';
import { describe, it, expect, vi } from 'vitest';
import { AddressStepComponent } from './address-step';
import { AuthStore } from '../../user/auth.store';
import { UserApi } from '../../user/user.api';
import { CommerceContextService } from '../../../core/commerce-context';
import { ShippingAddress } from '../checkout.models';

/**
 * The address form follows the shop's country.
 *
 * <p>The property under test is that an order abroad carries its own country
 * and no Indian GST state — a France cart once became an order with a Kolkata
 * address because the only form there was the Indian one.
 */
describe('address step', () => {

  const render = (country: string | null) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [AddressStepComponent],
      providers: [
        provideZonelessChangeDetection(),
        { provide: AuthStore, useValue: { isSignedIn: signal(false) } },
        { provide: UserApi, useValue: { addresses: vi.fn().mockResolvedValue([]),
                                        addAddress: vi.fn() } },
        { provide: CommerceContextService, useValue: { country: signal(country) } },
      ],
    });
    const fixture = TestBed.createComponent(AddressStepComponent);
    fixture.detectChanges();
    const emitted: ShippingAddress[] = [];
    fixture.componentInstance.confirmed.subscribe(a => emitted.push(a));
    return { el: fixture.nativeElement as HTMLElement, emitted };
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

  it('requires the state where carriers need one', () => {
    const { el } = render('US');
    const region = el.querySelector('#shipRegion') as HTMLInputElement;
    expect(region.required).toBe(true);
    expect(el.textContent).toContain('ZIP code');
  });

  it('does not require a postcode in the UAE, which has none', () => {
    const { el } = render('AE');
    expect((el.querySelector('#postalCode') as HTMLInputElement).required).toBe(false);
  });
});
