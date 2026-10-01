import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { PriceOverridesPageComponent } from './price-overrides.page';
import { PricingRulesApi, PriceOverride, OverrideScopeType } from './pricing-rules.api';

describe('negotiated price administration', () => {
  const row = (id: string): PriceOverride => ({
    id, scopeType: 'ORGANIZATION', partyId: 'acme', skuId: `sku-${id}`,
    currencyCode: 'USD', fixedPrice: 39, priority: 0, status: 'ACTIVE', version: 0,
  });

  const api = {
    overridesForParty: vi.fn(async () => [] as PriceOverride[]),
    overridesForSku: vi.fn(async () => [] as PriceOverride[]),
    createOverride: vi.fn(async () => 'override-id'),
    setOverrideStatus: vi.fn(async () => row('1')),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({ providers: [{ provide: PricingRulesApi, useValue: api }] });
  });

  const page = () => TestBed.runInInjectionContext(() => new PriceOverridesPageComponent()) as unknown as {
    lookupBy: 'party' | 'sku';
    lookupScope: OverrideScopeType; lookupPartyId: string; lookupSkuId: string;
    scopeType: OverrideScopeType; partyId: string; skuId: string;
    currencyCode: string; fixedPrice: number | null; reason: string;
    lookup(): Promise<void>;
    create(): Promise<void>;
    sprawl(): boolean;
    describeBand(o: PriceOverride): string;
    overrides(): readonly PriceOverride[] | null;
  };

  it('looks up by party or by SKU, not both', async () => {
    const component = page();
    component.lookupBy = 'party';
    component.lookupScope = 'CONTRACT';
    component.lookupPartyId = ' acme-2027 ';
    await component.lookup();
    expect(api.overridesForParty).toHaveBeenCalledWith('CONTRACT', 'acme-2027');
    expect(api.overridesForSku).not.toHaveBeenCalled();

    component.lookupBy = 'sku';
    component.lookupSkuId = 'sku-1';
    await component.lookup();
    expect(api.overridesForSku).toHaveBeenCalledWith('sku-1');
  });

  it('stays quiet while a party has a handful of negotiated prices', async () => {
    api.overridesForParty.mockResolvedValueOnce(
      Array.from({ length: 5 }, (_, i) => row(String(i))));
    const component = page();
    component.lookupBy = 'party';
    await component.lookup();
    expect(component.sprawl()).toBe(false);
  });

  it('warns once a party list looks like a price matrix rather than a negotiation', async () => {
    api.overridesForParty.mockResolvedValueOnce(
      Array.from({ length: 24 }, (_, i) => row(String(i))));
    const component = page();
    component.lookupBy = 'party';
    await component.lookup();
    expect(component.sprawl()).toBe(true);
  });

  it('does not warn when the same count is reached looking up one SKU', async () => {
    // Many parties negotiating one SKU is normal. Many SKUs for one party is
    // the shape that should have been a rule, and only that one is flagged.
    api.overridesForSku.mockResolvedValueOnce(
      Array.from({ length: 24 }, (_, i) => row(String(i))));
    const component = page();
    component.lookupBy = 'sku';
    await component.lookup();
    expect(component.sprawl()).toBe(false);
  });

  it('describes an unbounded quantity band as open-ended', () => {
    const component = page();
    expect(component.describeBand({ ...row('1'), minQuantity: 100, maxQuantity: undefined }))
      .toBe('100+');
    expect(component.describeBand(row('1'))).toBe('Any quantity');
  });

  it('trims identifiers before sending them', async () => {
    const component = page();
    await new Promise<void>(resolve => setTimeout(resolve, 0));
    component.partyId = ' acme ';
    component.skuId = ' sku-1 ';
    component.currencyCode = 'USD';
    component.fixedPrice = 39;
    await component.create();
    expect(api.createOverride).toHaveBeenCalledWith(expect.objectContaining({
      partyId: 'acme', skuId: 'sku-1', fixedPrice: 39,
    }));
  });
});
