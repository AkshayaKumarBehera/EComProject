import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { PriceRulesPageComponent } from './price-rules.page';
import { PricingRulesApi, PriceAdjustmentType, RuleScopeType, RuleTargetType } from './pricing-rules.api';

describe('pricing rules administration', () => {
  const api = {
    listRules: vi.fn(async () => []),
    createRule: vi.fn(async () => 'rule-id'),
    setRuleStatus: vi.fn(async () => ({}) as never),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({ providers: [{ provide: PricingRulesApi, useValue: api }] });
  });

  const page = () => TestBed.runInInjectionContext(() => new PriceRulesPageComponent()) as unknown as {
    code: string; name: string; adjustmentValue: number | null;
    scopeType: { set(v: RuleScopeType): void };
    scopeId: string;
    targetType: { set(v: RuleTargetType): void };
    targetId: string;
    adjustmentType: { set(v: PriceAdjustmentType): void };
    needsScopeId(): boolean; needsTargetId(): boolean; needsCurrency(): boolean;
    tierMin: number; tierMax: number | null; tierValue: number | null;
    tierType: PriceAdjustmentType;
    tiers(): readonly { minQuantity: number; maxQuantity: number | null }[];
    addTier(): void;
    reach(): string;
    create(): Promise<void>;
    error(): string | null;
  };

  /** The constructor starts a load; until it settles, busy() blocks every action. */
  const settle = () => new Promise<void>(resolve => setTimeout(resolve, 0));

  it('does not ask for a party id on a rule that names everyone', () => {
    const component = page();
    component.scopeType.set('GLOBAL');
    expect(component.needsScopeId()).toBe(false);
    component.scopeType.set('ORGANIZATION');
    expect(component.needsScopeId()).toBe(true);
  });

  it('asks for a currency only when the adjustment is an amount', () => {
    const component = page();
    component.adjustmentType.set('PERCENT_DISCOUNT');
    expect(component.needsCurrency()).toBe(false);
    component.adjustmentType.set('FIXED_PRICE');
    expect(component.needsCurrency()).toBe(true);
  });

  it('never sends a party id for a global rule, whatever was typed earlier', async () => {
    const component = page();
    await settle();
    component.code = 'EVERYONE';
    component.name = 'Everyone';
    component.adjustmentValue = 10;
    component.scopeType.set('ORGANIZATION');
    component.scopeId = 'left-over-id';
    // Switching to GLOBAL must drop it: the server rejects the pair, but sending
    // it at all would mean the form and the model disagreed about who is covered.
    component.scopeType.set('GLOBAL');
    component.targetType.set('ALL_PRODUCTS');
    component.targetId = 'left-over-target';
    await component.create();
    expect(api.createRule).toHaveBeenCalledWith(expect.objectContaining({
      scopeType: 'GLOBAL', scopeId: undefined, targetType: 'ALL_PRODUCTS', targetId: undefined,
    }));
  });

  it('accepts the 1-49 / 50-99 / 100+ shape', () => {
    const component = page();
    component.tierType = 'PERCENT_DISCOUNT';
    component.tierMin = 1; component.tierMax = 49; component.tierValue = 20;
    component.addTier();
    component.tierMin = 50; component.tierMax = 99; component.tierValue = 25;
    component.addTier();
    component.tierMin = 100; component.tierMax = null; component.tierValue = 30;
    component.addTier();

    expect(component.tiers().map(t => [t.minQuantity, t.maxQuantity]))
      .toEqual([[1, 49], [50, 99], [100, null]]);
    expect(component.error()).toBeNull();
  });

  it('refuses a band that overlaps another, and names both', () => {
    const component = page();
    component.tierType = 'PERCENT_DISCOUNT';
    component.tierMin = 1; component.tierMax = 49; component.tierValue = 20;
    component.addTier();
    component.tierMin = 40; component.tierMax = 60; component.tierValue = 22;
    component.addTier();

    expect(component.tiers()).toHaveLength(1);
    expect(component.error()).toContain('40–60');
    expect(component.error()).toContain('1–49');
  });

  it('refuses a band that overlaps an open-ended one', () => {
    const component = page();
    component.tierType = 'PERCENT_DISCOUNT';
    component.tierMin = 100; component.tierMax = null; component.tierValue = 30;
    component.addTier();
    component.tierMin = 500; component.tierMax = null; component.tierValue = 35;
    component.addTier();

    expect(component.tiers()).toHaveLength(1);
    expect(component.error()).toContain('100+');
  });

  it('states the reach of the rule before it is saved', () => {
    const component = page();
    component.scopeType.set('CONTRACT');
    component.scopeId = 'acme-2027';
    component.targetType.set('CATEGORY');
    component.targetId = 'shirts';
    component.adjustmentType.set('PERCENT_DISCOUNT');
    component.adjustmentValue = 25;
    expect(component.reach()).toBe('Applies 25% off to category shirts, for contract acme-2027.');
  });
});
