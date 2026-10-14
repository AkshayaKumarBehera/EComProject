import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, signal } from '@angular/core';
import { describe, it, expect, vi } from 'vitest';
import { AddressBookComponent } from './address-book';
import { UserApi } from './user.api';
import { CommerceContextService } from '../../core/commerce-context';
import { RegionsService } from '../../core/regions';

/**
 * The address book takes addresses in every country the shop delivers to —
 * it used to accept only Indian ones, so an address abroad could be used for
 * one order and never saved.
 */
describe('address book', () => {

  const render = (current: string) => {
    const api = {
      addresses: vi.fn().mockResolvedValue([]),
      addAddress: vi.fn().mockResolvedValue({ id: 'a-1' }),
      updateAddress: vi.fn(), deleteAddress: vi.fn(),
      setDefaultShipping: vi.fn().mockResolvedValue(undefined),
      setDefaultBilling: vi.fn().mockResolvedValue(undefined),
    };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [AddressBookComponent],
      providers: [
        provideZonelessChangeDetection(),
        { provide: UserApi, useValue: api },
        { provide: CommerceContextService, useValue: {
            country: signal(current),
            markets: signal([
              { code: 'INDIA', country: 'IN', countries: ['IN'] },
              { code: 'US', country: 'US', countries: ['US'] },
              { code: 'FR', country: 'FR', countries: ['FR'] },
            ]) } },
        { provide: RegionsService, useValue: { regionsOf: vi.fn((c: string) =>
            Promise.resolve(c === 'US' ? [{ code: 'NY', name: 'New York' }] : [])) } },
      ],
    });
    const fixture = TestBed.createComponent(AddressBookComponent);
    fixture.detectChanges();
    return { fixture, el: fixture.nativeElement as HTMLElement, api };
  };

  const open = async (fixture: ReturnType<typeof render>['fixture'], el: HTMLElement) => {
    (el.querySelector('.add-link') as HTMLButtonElement).click();
    await new Promise(r => setTimeout(r, 0));
    fixture.detectChanges();
  };

  const fill = (el: HTMLElement, values: Record<string, string>) => {
    for (const [name, value] of Object.entries(values)) {
      (el.querySelector(`[name="${name}"]`) as HTMLInputElement).value = value;
    }
  };

  it('offers every country the shop delivers to, starting at the current one', async () => {
    const { fixture, el } = render('US');
    await open(fixture, el);
    const country = el.querySelector('#country') as HTMLSelectElement;
    expect([...country.options].map(o => o.value).sort()).toEqual(['FR', 'IN', 'US']);
    expect(country.value).toBe('US');
    expect((el.querySelector('#state') as HTMLElement).tagName).toBe('SELECT');
  });

  it('saves a US address with its country and state', async () => {
    const { fixture, el, api } = render('US');
    await open(fixture, el);
    fill(el, { recipientName: 'Sam Lee', phone: '+1 212 555 0100', line1: '1 Main St',
               city: 'New York', state: 'NY', postalCode: '10001' });
    el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await new Promise(r => setTimeout(r, 0));

    expect(api.addAddress).toHaveBeenCalledWith(expect.objectContaining(
      { country: 'US', state: 'NY', postalCode: '10001' }));
  });

  it('keeps the Indian form for India', async () => {
    const { fixture, el } = render('IN');
    await open(fixture, el);
    expect(el.textContent).toContain('PIN code');
    expect(el.querySelector('#landmark')).not.toBeNull();
  });

  it('lets a customer make an address their default billing address, separately from shipping', async () => {
    const { fixture, el, api } = render('IN');
    await open(fixture, el);
    fill(el, { recipientName: 'Ananya Sen', phone: '9800000001', line1: '12 Park Street',
               city: 'Kolkata', state: 'West Bengal', postalCode: '700016' });
    (el.querySelector('[name="makeDefaultBilling"]') as HTMLInputElement).checked = true;
    (el.querySelector('[name="makeDefault"]') as HTMLInputElement).checked = false;
    el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await new Promise(r => setTimeout(r, 0));

    // Express checkout needs both defaults, so each has to be settable on its own.
    expect(api.setDefaultBilling).toHaveBeenCalledWith('a-1');
    expect(api.setDefaultShipping).not.toHaveBeenCalled();
  });
});
