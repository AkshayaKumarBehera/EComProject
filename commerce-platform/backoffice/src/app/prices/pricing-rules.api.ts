import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/**
 * Mirrors `PriceRuleAdminController` and `PriceOverrideAdminController`.
 *
 * <p>Separate from `PricesAdminApi` because they answer different questions: a
 * price list says what a thing costs, a rule says whose deal applies to it. They
 * were one screen once, and the screen could not explain which of the two a
 * merchandiser was about to write.
 */

/** Narrowest first. Matches `RuleScopeType`, including its order. */
export type RuleScopeType =
  | 'CUSTOMER' | 'CONTRACT' | 'ORGANIZATION' | 'ORGANIZATION_GROUP'
  | 'CUSTOMER_GROUP' | 'MARKET' | 'GLOBAL';

/** Narrowest first. Matches `RuleTargetType`. */
export type RuleTargetType =
  | 'SKU' | 'PRODUCT' | 'PRODUCT_GROUP' | 'COLLECTION' | 'BRAND' | 'CATEGORY' | 'ALL_PRODUCTS';

export type PriceAdjustmentType =
  | 'PERCENT_DISCOUNT' | 'FIXED_DISCOUNT' | 'PERCENT_MARKUP'
  | 'FIXED_MARKUP' | 'FIXED_PRICE' | 'PRICE_FACTOR';

export type StackingPolicy =
  | 'EXCLUSIVE' | 'BEST_PRICE' | 'STACKABLE' | 'STACKABLE_WITHIN_GROUP' | 'FIRST_MATCH';

export type PromotionPolicy = 'ALLOW_PROMOTIONS' | 'NO_PROMOTIONS' | 'SELECTED_PROMOTIONS_ONLY';

/** Scopes that name nobody, so the form must not ask for an id. */
export const SCOPES_WITHOUT_ID: readonly RuleScopeType[] = ['GLOBAL'];

/** Targets that name nothing, likewise. */
export const TARGETS_WITHOUT_ID: readonly RuleTargetType[] = ['ALL_PRODUCTS'];

/** Adjustments denominated in money, which therefore require a currency. */
export const MONETARY_ADJUSTMENTS: readonly PriceAdjustmentType[] =
  ['FIXED_DISCOUNT', 'FIXED_MARKUP', 'FIXED_PRICE'];

export interface TierRequest {
  readonly minQuantity: number;
  readonly maxQuantity?: number | null;
  readonly adjustmentType: PriceAdjustmentType;
  readonly adjustmentValue: number;
  readonly priority: number;
  readonly validFrom?: string;
  readonly validTo?: string;
}

export interface TierView extends TierRequest {
  readonly id: string;
}

export interface PriceRuleRequest {
  readonly code: string;
  readonly name: string;
  readonly description?: string;
  readonly scopeType: RuleScopeType;
  readonly scopeId?: string;
  readonly targetType: RuleTargetType;
  readonly targetId?: string;
  readonly adjustmentType: PriceAdjustmentType;
  readonly adjustmentValue: number;
  readonly currencyCode?: string;
  readonly marketId?: string;
  readonly websiteMarketId?: string;
  readonly storeId?: string;
  readonly priority: number;
  readonly stackingPolicy: StackingPolicy;
  readonly stackingGroup?: string;
  readonly promotionPolicy: PromotionPolicy;
  readonly validFrom?: string;
  readonly validTo?: string;
  readonly tiers: readonly TierRequest[];
}

export interface PriceRule extends Omit<PriceRuleRequest, 'tiers'> {
  readonly id: string;
  readonly status: string;
  readonly tiers: readonly TierView[];
  readonly version: number;
}

/** The three parties a price can actually be negotiated with. */
export type OverrideScopeType = Extract<RuleScopeType, 'CUSTOMER' | 'ORGANIZATION' | 'CONTRACT'>;

export interface PriceOverrideRequest {
  readonly scopeType: OverrideScopeType;
  readonly partyId: string;
  readonly skuId: string;
  readonly currencyCode: string;
  readonly fixedPrice: number;
  readonly listPrice?: number;
  readonly minQuantity?: number;
  readonly maxQuantity?: number;
  readonly reason?: string;
  readonly priority: number;
  readonly validFrom?: string;
  readonly validTo?: string;
}

export interface PriceOverride extends PriceOverrideRequest {
  readonly id: string;
  readonly status: string;
  readonly version: number;
}

@Injectable({ providedIn: 'root' })
export class PricingRulesApi {

  private readonly http = inject(HttpClient);
  private readonly rules = '/admin/v1/price-rules';
  private readonly overrides = '/admin/v1/price-overrides';

  listRules(): Promise<PriceRule[]> {
    return firstValueFrom(this.http.get<PriceRule[]>(this.rules));
  }

  rulesForScope(scopeType: RuleScopeType, scopeId?: string): Promise<PriceRule[]> {
    const params: Record<string, string> = { scopeType };
    if (scopeId) params['scopeId'] = scopeId;
    return firstValueFrom(this.http.get<PriceRule[]>(this.rules, { params }));
  }

  createRule(request: PriceRuleRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceRuleId: string }>(this.rules, request))
      .then(result => result.priceRuleId);
  }

  setRuleStatus(rule: PriceRule, status: string): Promise<PriceRule> {
    return firstValueFrom(this.http.patch<PriceRule>(
      `${this.rules}/${rule.id}/status`, { version: rule.version, status }));
  }

  overridesForParty(scopeType: OverrideScopeType, partyId: string): Promise<PriceOverride[]> {
    return firstValueFrom(this.http.get<PriceOverride[]>(this.overrides,
      { params: { scopeType, partyId } }));
  }

  overridesForSku(skuId: string): Promise<PriceOverride[]> {
    return firstValueFrom(this.http.get<PriceOverride[]>(this.overrides, { params: { skuId } }));
  }

  createOverride(request: PriceOverrideRequest): Promise<string> {
    return firstValueFrom(this.http.post<{ priceOverrideId: string }>(this.overrides, request))
      .then(result => result.priceOverrideId);
  }

  setOverrideStatus(override: PriceOverride, status: string): Promise<PriceOverride> {
    return firstValueFrom(this.http.patch<PriceOverride>(
      `${this.overrides}/${override.id}/status`, { version: override.version, status }));
  }
}
