import { Component, ChangeDetectionStrategy, input } from '@angular/core';
import { ProductTile } from '../../core/catalog.models';
import { ProductCardComponent } from '../product-card/product-card';

/**
 * A titled, horizontally-scrolling row of product tiles.
 *
 * <p>The home page's curated rails and a product page's "similar products" or
 * "recently viewed" are the same shape — a title, an optional link, a row of
 * tiles — so this is the one component both build on rather than each growing
 * its own markup.
 */
@Component({
  selector: 'app-product-rail',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ProductCardComponent],
  templateUrl: './product-rail.html',
  styleUrl: './product-rail.scss',
})
export class ProductRailComponent {
  readonly title = input.required<string>();
  readonly subtitle = input<string | null>(null);
  readonly viewAllHref = input<string | null>(null);
  readonly products = input.required<readonly ProductTile[]>();
}
