import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductCardComponent } from '../../shared/product-card/product-card';
import { HomeDataService } from './home.data';

/**
 * The home page.
 *
 * <p>Ordered by what an Indian fashion shopper actually does on arrival: look at
 * the campaign, jump to a category, then browse a curated rail. Everything above
 * the fold is server-rendered — this page is the primary organic landing surface,
 * and it has to be readable on a mid-range Android over patchy mobile data.
 *
 * <p>The delivery check sits high on purpose. "Do you deliver to my PIN code, and
 * can I pay cash?" is the question that decides whether the rest of the page is
 * worth reading, and burying it until checkout wastes the visit.
 */
@Component({
  selector: 'app-home-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent],
  templateUrl: './home.page.html',
  styleUrl: './home.page.scss',
})
export class HomePageComponent {
  protected readonly data = inject(HomeDataService);

  /**
   * Which hero slide is showing.
   *
   * <p>Advanced only by the customer. An auto-rotating hero moves the thing
   * someone is reading out from under them, and is one of the most reliably
   * disliked patterns in retail — so the controls exist and the timer does not.
   */
  protected readonly activeSlide = signal(0);

  protected step(delta: number): void {
    const count = this.data.hero().length;
    this.activeSlide.update(current => (current + delta + count) % count);
  }
}
