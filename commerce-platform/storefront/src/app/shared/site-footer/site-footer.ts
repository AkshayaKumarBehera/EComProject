import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { StoreContextService } from '../../core/store-context';

/**
 * The footer.
 *
 * <p>Four link columns in the order a customer needs them: the errand they came
 * to run, then help, then who we are. Grouping by *what the customer is trying
 * to do* rather than by which internal team owns the page is the difference
 * between a footer that gets used and one that only gets scrolled past.
 *
 * <p>The compliance block is not boilerplate. India's Legal Metrology
 * (Packaged Commodities) Rules require seller identity and contact details to be
 * available for goods sold online, and the Consumer Protection (E-Commerce)
 * Rules require a named grievance officer with a response window. Both live here
 * because they must be reachable from every page.
 */
@Component({
  selector: 'app-site-footer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './site-footer.html',
  styleUrl: './site-footer.scss',
})
export class SiteFooterComponent {

  private readonly context = inject(StoreContextService);

  protected readonly year = new Date().getFullYear();

  protected readonly payments = ['UPI', 'Cards', 'Net banking', 'Wallets', 'EMI', 'COD'];

  protected readonly social = [
    { name: 'Instagram', glyph: '◉', href: '#' },
    { name: 'Facebook',  glyph: '◈', href: '#' },
    { name: 'YouTube',   glyph: '▷', href: '#' },
    { name: 'Pinterest', glyph: '◍', href: '#' },
  ];

  protected readonly subscribed = signal(false);

  protected marketPath(path: string): string {
    return `/${this.context.market().urlPrefix}/${path}`;
  }

  /**
   * Acknowledges the signup.
   *
   * <p>There is no subscription endpoint yet, so this confirms locally rather
   * than posting into the void. Stated plainly here because a form that looks
   * like it worked and did nothing is worse than one that is honestly not
   * wired up.
   */
  protected subscribe(event: Event): void {
    event.preventDefault();
    (event.target as HTMLFormElement).reset();
    this.subscribed.set(true);
  }
}
