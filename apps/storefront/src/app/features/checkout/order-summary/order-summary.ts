import { Component, ChangeDetectionStrategy, inject, computed } from '@angular/core';
import { StoreContextService } from '../../../core/store-context';
import { formatMoney } from '../../../core/money';
import { CartStore } from '../../cart/cart.store';
import { CartLine } from '../../cart/cart.models';

/**
 * The right-hand rail: what is in the bag, when it arrives, and what is owed.
 *
 * <p>Present on both checkout steps and unchanged between them, because the
 * amount must not appear to shift as the customer moves through the funnel.
 * Every figure is read from the server's cart — nothing here adds anything up.
 */
@Component({
  selector: 'app-order-summary',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './order-summary.html',
  styleUrl: './order-summary.scss',
})
export class OrderSummaryComponent {

  protected readonly cart = inject(CartStore);
  private readonly context = inject(StoreContextService);

  protected readonly lines = this.cart.lines;

  /** The chosen mode's quote, which is what carries the arrival date. */
  protected readonly delivery = computed(() => {
    const code = this.cart.cart()?.deliveryModeCode;
    const options = this.cart.deliveryOptions();
    return options.find(o => o.code === code) ?? options[0] ?? null;
  });

  /**
   * The "was" price, shown struck through only when it is genuinely a saving.
   * When delivery is charged, or when the mode is free for every order anyway,
   * there is nothing to strike and claiming otherwise would be an invented
   * discount.
   */
  protected readonly deliveryWas = computed(() => {
    const quote = this.delivery();
    return quote && quote.free && quote.baseCost > 0 ? quote.baseCost : null;
  });

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected arrivesOn(iso: string): string {
    return new Date(iso + 'T00:00:00').toLocaleDateString(this.context.locale(),
      { day: 'numeric', month: 'short' });
  }

  /**
   * The name the server resolved for this line, or — for the rare variant the
   * catalogue can no longer find — a readable fallback built from the SKU
   * rather than a blank heading.
   */
  protected displayName(line: CartLine): string {
    return line.name
      ?? line.sku.replace(/-/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
  }
}
