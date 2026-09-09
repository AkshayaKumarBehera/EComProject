import { Component, ChangeDetectionStrategy, input, computed, inject } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { PriceRange } from '../../core/catalog.models';
import { formatMoney, discountPercent } from '../../core/money';

/**
 * The price block: current price, struck MRP, and the saving.
 *
 * <p>Three rules that are specific to this market and easy to get wrong:
 * <ul>
 *   <li>Prices are GST-inclusive, so this is the amount charged — no "+ taxes".</li>
 *   <li>A style whose SKUs differ in price shows "from ₹X"; a single figure would
 *       disagree with the product page and the customer notices at checkout.</li>
 *   <li>The saving is shown as a percentage, which is what Indian shoppers
 *       compare on, rather than as an absolute amount.</li>
 * </ul>
 */
@Component({
  selector: 'app-price',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './price.html',
  styleUrl: './price.scss',
})
export class PriceComponent {
  readonly range = input.required<PriceRange>();

  private readonly context = inject(StoreContextService);

  protected readonly now = computed(() =>
    formatMoney(this.range().from, this.context.currency(), this.context.locale()));

  protected readonly was = computed(() => {
    const mrp = this.range().highestMrp;
    return mrp && mrp > this.range().from
      ? formatMoney(mrp, this.context.currency(), this.context.locale())
      : null;
  });

  protected readonly off = computed(() =>
    discountPercent(this.range().from, this.range().highestMrp));
}
