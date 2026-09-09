import { Component, ChangeDetectionStrategy, input, signal } from '@angular/core';
import { CategoryNode } from '../../../core/catalog.models';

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
 */
@Component({
  selector: 'app-mega-menu',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './mega-menu.html',
  styleUrl: './mega-menu.scss',
})
export class MegaMenuComponent {
  readonly tree = input.required<readonly CategoryNode[]>();
  readonly marketPrefix = input<string>('in');

  protected readonly open = signal<string | null>(null);

  protected href(node: CategoryNode): string {
    return `/${this.marketPrefix()}/c/${node.code}`;
  }

  /**
   * On a touchscreen the first tap opens the panel instead of navigating; a
   * second tap on the same item follows the link. Pointer users get the panel on
   * hover, so their click always navigates.
   */
  protected toggle(event: MouseEvent, node: CategoryNode): void {
    if (!node.children.length) return;
    const coarsePointer = typeof matchMedia === 'function'
      && matchMedia('(hover: none)').matches;
    if (coarsePointer && this.open() !== node.code) {
      event.preventDefault();
      this.open.set(node.code);
    }
  }
}
