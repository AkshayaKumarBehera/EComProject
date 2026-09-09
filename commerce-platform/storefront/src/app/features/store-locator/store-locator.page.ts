import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreLocatorApi, StoreLocationView } from './store-locator.api';

/**
 * Real content for the "Store Locator" link every page's header and footer
 * already carry — previously dead (`href="/stores"`, no route behind it).
 * Public and unauthenticated on the backend, so this loads fine during SSR
 * too, unlike per-customer pages like Wishlist.
 */
@Component({
  selector: 'app-store-locator-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent],
  templateUrl: './store-locator.page.html',
  styleUrl: './store-locator.page.scss',
})
export class StoreLocatorPageComponent {

  private readonly api = inject(StoreLocatorApi);

  protected readonly locations = signal<readonly StoreLocationView[]>([]);
  protected readonly loading = signal(true);

  constructor() {
    void this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.locations.set(await this.api.list());
    this.loading.set(false);
  }
}
