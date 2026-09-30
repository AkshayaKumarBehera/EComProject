import { Component, ChangeDetectionStrategy, inject, signal, afterNextRender } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { NavigationStore } from '../../core/navigation.store';
import { AuthStore } from '../../features/user/auth.store';
import { CartStore } from '../../features/cart/cart.store';
import { MegaMenuComponent } from './mega-menu/mega-menu';
import { SearchBoxComponent } from '../search-box/search-box';
import { MarketSelectorComponent } from '../market-selector/market-selector';

/**
 * The site header.
 *
 * <p>Three bands, which is the established pattern for this category: a
 * promotional strip, a brand row carrying identity plus the utilities customers
 * reach for, and a dedicated navigation row. Splitting navigation onto its own
 * line is what lets a nine-item taxonomy breathe — collapsing it into the brand
 * row is where these headers usually go wrong.
 *
 * <p>Search sits in the centre of the brand row rather than behind an icon.
 * Ethnic-wear shoppers arrive knowing the garment word they want — kurta, saree,
 * lehenga — and hiding the field costs a tap on the most common entry path.
 */
@Component({
  selector: 'app-site-header',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MegaMenuComponent, SearchBoxComponent, MarketSelectorComponent],
  templateUrl: './site-header.html',
  styleUrl: './site-header.scss',
})
export class SiteHeaderComponent {
  protected readonly context = inject(StoreContextService);
  protected readonly navigation = inject(NavigationStore);
  protected readonly auth = inject(AuthStore);
  protected readonly cart = inject(CartStore);
  protected readonly marketsOpen = signal(false);
  protected readonly accountMenuOpen = signal(false);

  /** Signed out, the account icon goes to sign-in rather than to a guarded page. */
  protected accountHref(): string {
    return this.marketPath(this.auth.isSignedIn() ? 'account' : 'sign-in');
  }

  /** The root of another storefront, for the switcher — not a link inside this one. */
  protected rootOf(urlPrefix: string): string {
    return this.context.rootOf(urlPrefix);
  }

  protected marketPath(path: string): string {
    return this.context.path(path);
  }

  protected signOut(): void {
    this.auth.signOut();
    location.href = this.context.path();
  }

  constructor() {
    // Browser-only, via afterNextRender. On the server there is no catalogue API
    // to call, and an in-flight request keeps the renderer waiting for stability
    // — which failed prerendering outright rather than degrading. The fallback
    // tree is what SSR emits; the browser upgrades it after paint.
    afterNextRender(() => {
      void this.navigation.load();
      void this.cart.restore();
    });
  }
}
