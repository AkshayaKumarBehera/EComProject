import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, signal } from '@angular/core';
import { describe, it, expect, vi } from 'vitest';
import { AddressStepComponent } from './address-step';
import { AuthStore } from '../../user/auth.store';
import { UserApi } from '../../user/user.api';
import { CommerceContextService } from '../../../core/commerce-context';
import { RegionsService } from '../../../core/regions';
import { ShippingAddress } from '../checkout.models';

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
});
