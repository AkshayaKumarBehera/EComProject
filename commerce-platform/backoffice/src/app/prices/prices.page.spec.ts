import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { PricesAdminPageComponent } from './prices.page';
import { PricesAdminApi, FxGenerationPreview } from './prices.api';
import { ProductApi } from '../features/product/product.api';

describe('contextual pricing administration', () => {
  const api = {
    priceLists: vi.fn(async () => []),
    fxRates: vi.fn(async () => []),
    roundingRules: vi.fn(async () => []),
    createPriceList: vi.fn(async () => 'list-id'),
    generateFxPrice: vi.fn(async () => 'entry-id'),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({ providers: [
      { provide: PricesAdminApi, useValue: api },
      { provide: ProductApi, useValue: {} },
    ] });
  });

  const page = () => TestBed.runInInjectionContext(() => new PricesAdminPageComponent()) as unknown as {
    listCode: string; listName: string; listCurrency: string;
    createPriceList(): Promise<void>;
    fxSourcePriceEntryId: string; fxTargetPriceListId: string;
    fxPreview: { set(value: FxGenerationPreview | null): void };
    generatePrice(): Promise<void>;
    error(): string | null;
  };

  it('creates retail lists using a supported commercial type', async () => {
    const component = page();
    component.listCode = 'USA-RETAIL';
    component.listName = 'USA retail';
    component.listCurrency = 'USD';
    await component.createPriceList();
    expect(api.createPriceList).toHaveBeenCalledWith(expect.objectContaining({
      currency: 'USD', priceType: 'MARKET',
    }));
  });

  it('requires a new preview after changing the generation target', async () => {
    const component = page();
    // Let initial configuration loading finish before asserting action errors.
    await Promise.resolve();
    component.fxPreview.set({
      sourcePriceEntryId: 'source', targetPriceListId: 'reviewed-target',
      baseCurrency: 'INR', targetCurrency: 'USD', fxRateId: 'rate', fxRate: 0.01179,
      sourcePrice: 3499, rawConvertedPrice: 41.25321, currencyRoundedPrice: 41.25,
      suggestedPrice: 41.99, roundingRule: 'USD-END-99', existingPrice: null,
      existingSource: null, protectedManualPrice: false,
    });
    component.fxSourcePriceEntryId = 'source';
    component.fxTargetPriceListId = 'unreviewed-target';
    await component.generatePrice();
    expect(api.generateFxPrice).not.toHaveBeenCalled();
    expect(component.error()).toContain('Preview the price again');
  });
});
