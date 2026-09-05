import { Component, ChangeDetectionStrategy, input, inject } from '@angular/core';
import { StoreContextService } from '../../core/store-context';

export type CheckoutStage = 'cart' | 'address' | 'payment';

/**
 * The header worn by the bag and checkout pages.
 *
 * <p>It replaces the site header rather than sitting under it. Checkout is a
 * funnel, and every navigation affordance in it is an exit: the mega-menu,
 * search and the promotional strip all lead away from the one action the page
 * exists for. What remains is the wordmark — still a way back, deliberately the
 * only one — and a progress rail that answers "how much more of this is there".
 */
@Component({
  selector: 'app-checkout-header',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './checkout-header.html',
  styleUrl: './checkout-header.scss',
})
export class CheckoutHeaderComponent {

  readonly stage = input.required<CheckoutStage>();

  private readonly context = inject(StoreContextService);

  protected readonly stages: readonly { id: CheckoutStage; label: string }[] = [
    { id: 'cart', label: 'Bag' },
    { id: 'address', label: 'Address' },
    { id: 'payment', label: 'Payment' },
  ];

  protected index(stage: CheckoutStage): number {
    return this.stages.findIndex(s => s.id === stage);
  }

  protected state(stage: CheckoutStage): 'done' | 'current' | 'todo' {
    const here = this.index(this.stage());
    const at = this.index(stage);
    return at < here ? 'done' : at === here ? 'current' : 'todo';
  }

  protected get home(): string {
    return `/${this.context.market().urlPrefix}`;
  }
}
