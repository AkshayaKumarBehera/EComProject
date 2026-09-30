import { Component, ChangeDetectionStrategy, inject, input, signal } from '@angular/core';
import { NavItem } from '../../../core/navigation.models';
import { StoreContextService } from '../../../core/store-context';

/**
 * The main navigation with its drop-down panels.
 *
 * <p>Every department and every column heading is a real link, not just a hover
 * target. A customer who wants "Women" wholesale must be able to click it, and a
 * menu whose top level only opens a panel is a well-known way to strand people —
 * and to hide half the taxonomy from search.
 *
 * <p>Opens on hover for pointers and on click for everything else, because a
 * hover-only menu is unreachable by keyboard and unusable on a touchscreen.
 *
 * <p>Takes {@link NavItem}s rather than the category tree: the same menu may be
 * derived from the catalogue or published from the Backoffice, and this
 * component should render either without knowing which.
 */
@Component({
  selector: 'app-mega-menu',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './mega-menu.html',
  styleUrl: './mega-menu.scss',
})
export class MegaMenuComponent {
  readonly items = input.required<readonly NavItem[]>();

  private readonly context = inject(StoreContextService);

  protected readonly open = signal<string | null>(null);

  /**
   * Built through the store context rather than from a `marketPrefix` input.
   *
   * <p>The input defaulted to the literal `'in'`, so a deployment that is not
   * India rendered a whole navigation tree pointing at a market it does not
   * have — and passing the prefix down meant this component built links its own
   * way, which is exactly what {@link StoreContextService#path} exists to stop.
   *
   * <p>Resolved here rather than stored on the item so that switching market
   * re-points every link; a precomputed href would keep pointing at the market
   * that happened to be current when the menu loaded.
   *
   * @returns null for a heading, which renders as text rather than a link.
   */
  protected href(item: NavItem): string | null {
    const target = item.target;
    switch (target.kind) {
      case 'category': return this.context.path('c', target.code);
      case 'external': return target.url;
      case 'none': return null;
    }
  }

  /** Sale is styled apart from the rest of the menu, wherever it comes from. */
  protected isSale(item: NavItem): boolean {
    return item.target.kind === 'category' && item.target.code === 'sale';
  }

  /**
   * On a touchscreen the first tap opens the panel instead of navigating; a
   * second tap on the same item follows the link. Pointer users get the panel on
   * hover, so their click always navigates.
   */
  protected toggle(event: MouseEvent, item: NavItem): void {
    if (!item.children.length) return;
    const coarsePointer = typeof matchMedia === 'function'
      && matchMedia('(hover: none)').matches;
    if (coarsePointer && this.open() !== item.key) {
      event.preventDefault();
      this.open.set(item.key);
    }
  }
}
