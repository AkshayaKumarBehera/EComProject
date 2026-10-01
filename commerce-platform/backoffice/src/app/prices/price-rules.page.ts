import { Component, ChangeDetectionStrategy, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  PricingRulesApi, PriceRule, PriceRuleRequest, TierRequest,
  RuleScopeType, RuleTargetType, PriceAdjustmentType, StackingPolicy, PromotionPolicy,
  SCOPES_WITHOUT_ID, TARGETS_WITHOUT_ID, MONETARY_ADJUSTMENTS,
} from './pricing-rules.api';

/**
 * Reusable pricing rules.
 *
 * <p>The screen that replaced writing a price per customer per SKU. One rule
 * here covers a whole category for a whole contract, so the page is built to
 * make the reach of what you are writing obvious before you save it — see
 * {@link reach}.
 */
@Component({
  selector: 'app-price-rules-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './price-rules.page.html',
  styleUrl: './pricing-rules.scss',
})
export class PriceRulesPageComponent {

  private readonly api = inject(PricingRulesApi);

  protected readonly rules = signal<readonly PriceRule[]>([]);
  protected readonly status = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly expanded = signal<ReadonlySet<string>>(new Set());

  protected readonly scopeTypes: readonly RuleScopeType[] = [
    'CUSTOMER', 'CONTRACT', 'ORGANIZATION', 'ORGANIZATION_GROUP',
    'CUSTOMER_GROUP', 'MARKET', 'GLOBAL',
  ];
  protected readonly targetTypes: readonly RuleTargetType[] = [
    'SKU', 'PRODUCT', 'PRODUCT_GROUP', 'COLLECTION', 'BRAND', 'CATEGORY', 'ALL_PRODUCTS',
  ];
  protected readonly adjustmentTypes: readonly PriceAdjustmentType[] = [
    'PERCENT_DISCOUNT', 'FIXED_DISCOUNT', 'PERCENT_MARKUP',
    'FIXED_MARKUP', 'FIXED_PRICE', 'PRICE_FACTOR',
  ];
  protected readonly stackingPolicies: readonly StackingPolicy[] = [
    'EXCLUSIVE', 'BEST_PRICE', 'STACKABLE', 'STACKABLE_WITHIN_GROUP', 'FIRST_MATCH',
  ];

  protected code = '';
  protected name = '';
  protected description = '';
  protected readonly scopeType = signal<RuleScopeType>('ORGANIZATION');
  protected scopeId = '';
  protected readonly targetType = signal<RuleTargetType>('ALL_PRODUCTS');
  protected targetId = '';
  protected readonly adjustmentType = signal<PriceAdjustmentType>('PERCENT_DISCOUNT');
  protected adjustmentValue: number | null = null;
  protected currencyCode = '';
  protected marketId = '';
  protected websiteMarketId = '';
  protected storeId = '';
  protected priority = 0;
  protected readonly stackingPolicy = signal<StackingPolicy>('EXCLUSIVE');
  protected stackingGroup = '';
  protected promotionPolicy: PromotionPolicy = 'ALLOW_PROMOTIONS';
  protected validFrom = '';
  protected validTo = '';

  protected readonly tiers = signal<readonly TierRequest[]>([]);
  protected tierMin = 1;
  protected tierMax: number | null = null;
  protected tierType: PriceAdjustmentType = 'PERCENT_DISCOUNT';
  protected tierValue: number | null = null;

  /** GLOBAL applies to everyone, so asking for a party id would be a trap. */
  protected readonly needsScopeId = computed(() => !SCOPES_WITHOUT_ID.includes(this.scopeType()));
  protected readonly needsTargetId = computed(() => !TARGETS_WITHOUT_ID.includes(this.targetType()));
  protected readonly needsCurrency = computed(() =>
    MONETARY_ADJUSTMENTS.includes(this.adjustmentType())
    || this.tiers().some(tier => MONETARY_ADJUSTMENTS.includes(tier.adjustmentType)));
  protected readonly needsStackingGroup = computed(() =>
    this.stackingPolicy() === 'STACKABLE_WITHIN_GROUP');

  /**
   * A plain-English restatement of what is about to be saved.
   *
   * <p>The whole point of this model is that one row reaches many SKUs, and that
   * is exactly what makes a mistyped scope expensive. Saying it back before the
   * save is cheaper than discovering it in a margin report.
   */
  protected readonly reach = computed(() => {
    const target = this.targetType() === 'ALL_PRODUCTS'
      ? 'every product'
      : `${this.humanise(this.targetType())} ${this.targetId.trim() || '(not chosen)'}`;
    const who = this.scopeType() === 'GLOBAL'
      ? 'every customer'
      : `${this.humanise(this.scopeType())} ${this.scopeId.trim() || '(not chosen)'}`;
    const value = this.adjustmentValue;
    if (value == null) return `Applies to ${target}, for ${who}.`;
    return `Applies ${this.describeAdjustment(this.adjustmentType(), value)} to ${target}, for ${who}.`;
  });

  constructor() { void this.load(); }

  protected async load(): Promise<void> {
    this.busy.set(true);
    try {
      this.rules.set(await this.api.listRules());
      this.error.set(null);
    } catch (failure: unknown) {
      this.error.set(this.problemDetail(failure, 'Could not load pricing rules.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected addTier(): void {
    if (this.tierValue == null) return;
    const tier: TierRequest = {
      minQuantity: this.tierMin,
      maxQuantity: this.tierMax ?? null,
      adjustmentType: this.tierType,
      adjustmentValue: this.tierValue,
      priority: 0,
    };
    const overlap = this.tiers().find(existing => this.overlaps(existing, tier));
    if (overlap) {
      // The database refuses overlapping bands and so does the service. Saying
      // it here as well is not belt and braces: it is the only one of the three
      // that can name the band you collided with while you can still fix it.
      this.error.set(
        `Quantity band ${this.describeBand(tier)} overlaps ${this.describeBand(overlap)}. `
        + 'Every quantity must fall in exactly one band.');
      return;
    }
    this.error.set(null);
    this.tiers.set([...this.tiers(), tier].sort((a, b) => a.minQuantity - b.minQuantity));
    this.tierMin = (this.tierMax ?? this.tierMin) + 1;
    this.tierMax = null;
    this.tierValue = null;
  }

  protected removeTier(tier: TierRequest): void {
    this.tiers.set(this.tiers().filter(existing => existing !== tier));
  }

  protected describeBand(tier: TierRequest): string {
    return tier.maxQuantity == null
      ? `${tier.minQuantity}+`
      : `${tier.minQuantity}–${tier.maxQuantity}`;
  }

  protected describeAdjustment(type: PriceAdjustmentType, value: number): string {
    switch (type) {
      case 'PERCENT_DISCOUNT': return `${value}% off`;
      case 'PERCENT_MARKUP': return `${value}% on top`;
      case 'FIXED_DISCOUNT': return `${value} off`;
      case 'FIXED_MARKUP': return `${value} on top`;
      case 'FIXED_PRICE': return `a fixed price of ${value}`;
      case 'PRICE_FACTOR': return `a factor of ${value}`;
    }
  }

  protected humanise(value: string): string {
    return value.toLowerCase().replace(/_/g, ' ');
  }

  protected toggle(ruleId: string): void {
    const next = new Set(this.expanded());
    if (!next.delete(ruleId)) next.add(ruleId);
    this.expanded.set(next);
  }

  protected async create(): Promise<void> {
    if (!this.code.trim() || !this.name.trim() || this.adjustmentValue == null || this.busy()) return;
    const request: PriceRuleRequest = {
      code: this.code.trim(),
      name: this.name.trim(),
      description: this.optional(this.description),
      scopeType: this.scopeType(),
      scopeId: this.needsScopeId() ? this.optional(this.scopeId) : undefined,
      targetType: this.targetType(),
      targetId: this.needsTargetId() ? this.optional(this.targetId) : undefined,
      adjustmentType: this.adjustmentType(),
      adjustmentValue: this.adjustmentValue,
      currencyCode: this.optional(this.currencyCode),
      marketId: this.optional(this.marketId),
      websiteMarketId: this.optional(this.websiteMarketId),
      storeId: this.optional(this.storeId),
      priority: this.priority,
      stackingPolicy: this.stackingPolicy(),
      stackingGroup: this.needsStackingGroup() ? this.optional(this.stackingGroup) : undefined,
      promotionPolicy: this.promotionPolicy,
      validFrom: this.instant(this.validFrom),
      validTo: this.instant(this.validTo),
      tiers: this.tiers(),
    };
    await this.run(async () => {
      await this.api.createRule(request);
      await this.load();
      this.tiers.set([]);
      this.code = '';
      this.name = '';
      this.adjustmentValue = null;
    }, 'Rule created in DRAFT — activate it when the deal starts.');
  }

  protected async setStatus(rule: PriceRule, status: string): Promise<void> {
    await this.run(async () => {
      await this.api.setRuleStatus(rule, status);
      await this.load();
    }, `Rule ${rule.code} is now ${status}.`);
  }

  private overlaps(left: TierRequest, right: TierRequest): boolean {
    const leftEnd = left.maxQuantity ?? Number.MAX_SAFE_INTEGER;
    const rightEnd = right.maxQuantity ?? Number.MAX_SAFE_INTEGER;
    return left.minQuantity <= rightEnd && right.minQuantity <= leftEnd;
  }

  private optional(value: string): string | undefined {
    return value.trim() || undefined;
  }

  private instant(value: string): string | undefined {
    return value ? new Date(value).toISOString() : undefined;
  }

  private problemDetail(failure: unknown, fallback: string): string {
    const problem = failure as { error?: { detail?: string } };
    return problem?.error?.detail ?? fallback;
  }

  private async run(action: () => Promise<void>, confirmation: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    this.status.set(null);
    try {
      await action();
      this.status.set(confirmation);
    } catch (failure: unknown) {
      this.error.set(this.problemDetail(failure, 'That action failed.'));
    } finally {
      this.busy.set(false);
    }
  }
}
