import { Component, ChangeDetectionStrategy, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  PricingRulesApi, PriceOverride, PriceOverrideRequest, OverrideScopeType,
} from './pricing-rules.api';

/**
 * Negotiated SKU prices.
 *
 * <p>Deliberately a separate screen from rules rather than a tab on one. The
 * separation is the guard rail: thirty rows here is a real contract, and a
 * merchandiser working through a list of fifty is expressing something that
 * should have been a rule. The page says so out loud once the count gets
 * suspicious — see {@link sprawl}.
 */
@Component({
  selector: 'app-price-overrides-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './price-overrides.page.html',
  styleUrl: './pricing-rules.scss',
})
export class PriceOverridesPageComponent {

  private readonly api = inject(PricingRulesApi);

  protected readonly overrides = signal<readonly PriceOverride[] | null>(null);
  protected readonly status = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly partyScopes: readonly OverrideScopeType[] =
    ['CUSTOMER', 'CONTRACT', 'ORGANIZATION'];

  protected lookupBy: 'party' | 'sku' = 'party';
  protected lookupScope: OverrideScopeType = 'ORGANIZATION';
  protected lookupPartyId = '';
  protected lookupSkuId = '';

  protected scopeType: OverrideScopeType = 'ORGANIZATION';
  protected partyId = '';
  protected skuId = '';
  protected currencyCode = 'USD';
  protected fixedPrice: number | null = null;
  protected listPrice: number | null = null;
  protected minQuantity: number | null = null;
  protected maxQuantity: number | null = null;
  protected reason = '';
  protected priority = 0;
  protected validFrom = '';
  protected validTo = '';

  /**
   * Whether this party has enough overrides that a rule was probably the right
   * answer. Twenty is not a hard limit — nothing is refused — it is the point at
   * which a per-SKU list stops looking like a negotiation and starts looking
   * like the matrix this model exists to avoid.
   */
  protected readonly sprawl = computed(() => {
    const rows = this.overrides();
    return rows !== null && this.lookupBy === 'party' && rows.length >= 20;
  });

  protected async lookup(): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    this.status.set(null);
    try {
      this.overrides.set(this.lookupBy === 'party'
        ? await this.api.overridesForParty(this.lookupScope, this.lookupPartyId.trim())
        : await this.api.overridesForSku(this.lookupSkuId.trim()));
    } catch (failure: unknown) {
      this.overrides.set(null);
      this.error.set(this.problemDetail(failure, 'Could not load overrides.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async create(): Promise<void> {
    if (!this.partyId.trim() || !this.skuId.trim() || this.fixedPrice == null || this.busy()) return;
    const request: PriceOverrideRequest = {
      scopeType: this.scopeType,
      partyId: this.partyId.trim(),
      skuId: this.skuId.trim(),
      currencyCode: this.currencyCode.trim(),
      fixedPrice: this.fixedPrice,
      listPrice: this.listPrice ?? undefined,
      minQuantity: this.minQuantity ?? undefined,
      maxQuantity: this.maxQuantity ?? undefined,
      reason: this.reason.trim() || undefined,
      priority: this.priority,
      validFrom: this.instant(this.validFrom),
      validTo: this.instant(this.validTo),
    };
    await this.run(async () => {
      await this.api.createOverride(request);
      this.skuId = '';
      this.fixedPrice = null;
      this.listPrice = null;
      if (this.overrides() !== null) await this.lookup();
    }, 'Negotiated price saved.');
  }

  protected async setStatus(override: PriceOverride, status: string): Promise<void> {
    await this.run(async () => {
      await this.api.setOverrideStatus(override, status);
      await this.lookup();
    }, `Override is now ${status}.`);
  }

  protected describeBand(override: PriceOverride): string {
    if (override.minQuantity == null && override.maxQuantity == null) return 'Any quantity';
    if (override.maxQuantity == null) return `${override.minQuantity}+`;
    return `${override.minQuantity ?? 1}–${override.maxQuantity}`;
  }

  protected humanise(value: string): string {
    return value.toLowerCase().replace(/_/g, ' ');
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
