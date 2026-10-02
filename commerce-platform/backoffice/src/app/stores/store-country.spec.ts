import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, Type } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { StoreDeliveryCountriesComponent } from './store-delivery-countries';
import { StoreTaxCountriesComponent } from './store-tax-countries';
import { StoreCountryApi, CountryMethod, ClassRates } from './store-country.api';
import { NotificationService } from '../core/notification.service';
import { ConfirmationService } from '../core/confirmation.service';

/**
 * Shipping and tax configured per country of a Base Store.
 *
 * <p>What these pin is that each screen shows the result after inheritance —
 * what a shopper in that country will actually be charged — and sends exactly
 * what the operator chose, in the units the server expects.
 */
const method = (over: Partial<CountryMethod> = {}): CountryMethod => ({
  modeCode: 'standard', name: 'Standard', leadTimeDays: 4, availability: 'INHERIT',
  offered: true, ratesSource: 'STORE', currency: 'EUR',
  rungs: [{ minOrderValue: 0, cost: 5 }, { minOrderValue: 50, cost: 0 }], ...over,
});

const makeApi = () => ({
  countries: vi.fn().mockResolvedValue([
    { country: 'DE', currency: 'EUR', marketCode: 'DE' },
    { country: 'FR', currency: 'EUR', marketCode: 'FR' },
  ]),
  delivery: vi.fn().mockResolvedValue([method()]),
  setAvailability: vi.fn().mockResolvedValue(undefined),
  replaceRates: vi.fn().mockResolvedValue(undefined),
  tax: vi.fn().mockResolvedValue([] as ClassRates[]),
  regions: vi.fn().mockResolvedValue([]),
  addTaxRate: vi.fn().mockResolvedValue(undefined),
  removeTaxRate: vi.fn().mockResolvedValue(undefined),
});

let api: ReturnType<typeof makeApi>;
let notifications: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

async function render<T>(type: Type<T>) {
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [
      provideZonelessChangeDetection(),
      { provide: StoreCountryApi, useValue: api },
      { provide: NotificationService, useValue: notifications },
      { provide: ConfirmationService, useValue: { confirm: vi.fn().mockResolvedValue(true) } },
    ],
  });
  const fixture = TestBed.createComponent(type);
  fixture.componentRef.setInput('storeId', 'store-1');
  fixture.detectChanges();
  await new Promise(r => setTimeout(r, 0));
  await fixture.whenStable();
  fixture.detectChanges();
  return fixture;
}

const text = (f: { nativeElement: HTMLElement }) => f.nativeElement.textContent ?? '';
const instance = (f: { componentInstance: unknown }) => f.componentInstance as Record<string, any>;

beforeEach(() => {
  api = makeApi();
  notifications = { success: vi.fn(), error: vi.fn() };
});

describe('delivery methods per country', () => {

  it('opens on the first country, priced in its own currency', async () => {
    await render(StoreDeliveryCountriesComponent);

    expect(api.delivery).toHaveBeenCalledWith('store-1', 'DE', 'EUR');
  });

  it('reads the tier ladder as a sentence, not a table of numbers', async () => {
    const f = await render(StoreDeliveryCountriesComponent);

    expect(text(f)).toContain('under');
    expect(text(f)).toContain('free from');
  });

  it('says plainly when a method cannot be priced in this country', async () => {
    api.delivery.mockResolvedValue([method({ ratesSource: 'NONE', offered: false, rungs: [] })]);
    const f = await render(StoreDeliveryCountriesComponent);

    // "Offered" with no price is a method checkout cannot actually show.
    expect(text(f)).toContain('cannot be offered');
    expect(text(f)).toContain('NOT SHOWN');
  });

  it('sends null when a country goes back to following the store', async () => {
    const f = await render(StoreDeliveryCountriesComponent);
    await instance(f)['setAvailability'](method(), 'INHERIT');

    expect(api.setAvailability).toHaveBeenCalledWith('store-1', 'DE', 'standard', null);
  });

  it('switches a method off for one country', async () => {
    const f = await render(StoreDeliveryCountriesComponent);
    await instance(f)['setAvailability'](method(), 'NOT_OFFERED');

    expect(api.setAvailability).toHaveBeenCalledWith('store-1', 'DE', 'standard', false);
  });

  it('saves the whole tier list, sorted, in the country currency', async () => {
    const f = await render(StoreDeliveryCountriesComponent);
    const c = instance(f);
    c['startEditing'](method());
    c['draft'] = [{ from: '60', cost: '0' }, { from: '0', cost: '9' }];
    await c['saveTiers'](method());

    expect(api.replaceRates).toHaveBeenCalledWith('store-1', 'DE', 'standard', 'EUR',
      [{ minOrderValue: 0, cost: 9 }, { minOrderValue: 60, cost: 0 }]);
  });

  it('starts editing from the tiers in force, not from blank', async () => {
    const f = await render(StoreDeliveryCountriesComponent);
    const c = instance(f);
    c['startEditing'](method());

    expect(c['draft']).toEqual([{ from: '0', cost: '5' }, { from: '50', cost: '0' }]);
  });

  it('returns a country to the store-wide tiers by sending an empty list', async () => {
    const f = await render(StoreDeliveryCountriesComponent);
    await instance(f)['useStoreWide'](method({ ratesSource: 'COUNTRY' }));

    expect(api.replaceRates).toHaveBeenCalledWith('store-1', 'DE', 'standard', 'EUR', []);
  });

  it('shows what the server refused rather than looking saved', async () => {
    api.replaceRates.mockRejectedValue({ error: { detail: 'The first tier must start at 0' } });
    const f = await render(StoreDeliveryCountriesComponent);
    const c = instance(f);
    c['startEditing'](method());
    c['draft'] = [{ from: '10', cost: '4' }];
    await c['saveTiers'](method());
    f.detectChanges();

    expect(text(f)).toContain('must start at 0');
    // The editor stays open so the operator can fix it.
    expect(c['editing']()).toBe('standard');
  });
});

describe('tax rates per country', () => {

  const klass = (over: Partial<ClassRates> = {}): ClassRates => ({
    taxClassCode: 'goods', taxClassName: 'Goods', source: 'PLATFORM',
    effective: [{ id: 'p1', region: null, ratePercent: 19, minItemValue: null, storeOwned: false }],
    platformRates: [{ id: 'p1', region: null, ratePercent: 19, minItemValue: null, storeOwned: false }],
    ...over,
  });

  it('sends the rate as a percentage, exactly as typed', async () => {
    api.tax.mockResolvedValue([klass()]);
    const f = await render(StoreTaxCountriesComponent);
    const c = instance(f);
    c['newClass'] = 'goods';
    c['newRate'] = '7';
    await c['addRate']();

    // 7, not 0.07: the server converts, in one place.
    expect(api.addTaxRate).toHaveBeenCalledWith('store-1', 'DE', 'goods', 7, null, null);
  });

  it('warns when a class would be taxed at 0 in this country', async () => {
    api.tax.mockResolvedValue([klass({ source: 'NONE', effective: [], platformRates: [] })]);
    const f = await render(StoreTaxCountriesComponent);

    expect(text(f)).toContain('taxed at 0%');
  });

  it('keeps the overridden platform rate visible', async () => {
    api.tax.mockResolvedValue([klass({
      source: 'STORE',
      effective: [{ id: 's1', region: null, ratePercent: 7, minItemValue: null, storeOwned: true }],
    })]);
    const f = await render(StoreTaxCountriesComponent);

    expect(text(f)).toContain('7%');
    expect(text(f)).toContain('19%');
    expect(f.nativeElement.querySelector('.overridden')).not.toBeNull();
  });

  it('removes only the store\'s own rate', async () => {
    const own = { id: 's1', region: null, ratePercent: 7, minItemValue: null, storeOwned: true };
    api.tax.mockResolvedValue([klass({ source: 'STORE', effective: [own] })]);
    const f = await render(StoreTaxCountriesComponent);
    await instance(f)['removeRate'](klass({ source: 'STORE', effective: [own] }), own);

    expect(api.removeTaxRate).toHaveBeenCalledWith('store-1', 'DE', 's1');
  });

  it('refuses to send without a class and a rate', async () => {
    api.tax.mockResolvedValue([klass()]);
    const f = await render(StoreTaxCountriesComponent);
    const c = instance(f);
    c['newRate'] = '';
    await c['addRate']();

    expect(api.addTaxRate).not.toHaveBeenCalled();
  });

  describe('by state or province', () => {
    const US = [{ country: 'US', currency: 'USD', marketCode: 'US' }];
    const STATES = [{ code: 'NY', name: 'New York' }, { code: 'OR', name: 'Oregon' }];

    it('offers the country\'s states as a list, not free text', async () => {
      api.countries.mockResolvedValue(US);
      api.regions.mockResolvedValue(STATES);
      api.tax.mockResolvedValue([klass({ source: 'NONE', effective: [], platformRates: [] })]);
      const f = await render(StoreTaxCountriesComponent);

      const select = f.nativeElement.querySelector('select[name="newRegion"]') as HTMLSelectElement;
      expect(select).not.toBeNull();
      expect([...select.options].map(o => o.value)).toEqual(['', 'NY', 'OR']);
      expect(api.regions).toHaveBeenCalledWith('store-1', 'US');
    });

    it('sends the chosen state\'s code', async () => {
      api.countries.mockResolvedValue(US);
      api.regions.mockResolvedValue(STATES);
      api.tax.mockResolvedValue([klass()]);
      const f = await render(StoreTaxCountriesComponent);
      const c = instance(f);
      c['newClass'] = 'goods';
      c['newRate'] = '8.875';
      c['newRegion'] = 'NY';
      await c['addRate']();

      expect(api.addTaxRate).toHaveBeenCalledWith('store-1', 'US', 'goods', 8.875, 'NY', null);
    });

    it('names the state a rate applies in, and says other states are untaxed', async () => {
      api.countries.mockResolvedValue(US);
      api.regions.mockResolvedValue(STATES);
      const ny = { id: 's1', region: 'NY', ratePercent: 8.875, minItemValue: null, storeOwned: true };
      api.tax.mockResolvedValue([klass({ source: 'STORE', effective: [ny], platformRates: [] })]);
      const f = await render(StoreTaxCountriesComponent);

      expect(text(f)).toContain('New York (NY) only');
      expect(text(f)).toContain('any other region of US are taxed at 0%');
    });

    it('offers no region for a country without them', async () => {
      api.tax.mockResolvedValue([klass()]);
      const f = await render(StoreTaxCountriesComponent);

      expect(f.nativeElement.querySelector('[name="newRegion"]')).toBeNull();
    });
  });
});
