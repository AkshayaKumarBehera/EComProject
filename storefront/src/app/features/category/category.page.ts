import { Component, ChangeDetectionStrategy, inject, signal, computed, input, effect,
  viewChild, ElementRef, PLATFORM_ID, DestroyRef } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductCardComponent } from '../../shared/product-card/product-card';
import { CatalogApi } from '../../core/catalog.api';
import { StoreContextService } from '../../core/store-context';
import { CategoryNode, Facet, ProductListItem, ProductTile } from '../../core/catalog.models';
import { buildFilterSections, DISCOUNT_PRESETS, FilterSection } from '../../core/facet-order';
import { WishlistStore } from '../wishlist/wishlist.store';
import { AuthStore } from '../user/auth.store';

/** How many products one fetch loads, whether the first screen or a scroll-triggered one. */
const PAGE_SIZE = 20;

/**
 * Category landing and product listing, in one page.
 *
 * <p>Deliberately one component rather than two. A department like "Women" is
 * mostly a set of subcategory tiles; a leaf like "Kurtas" is mostly a product
 * grid — but both show breadcrumbs, both show a heading, and most real
 * categories want a little of each. Splitting them would duplicate all of that
 * and force a routing decision on data the router does not have yet.
 */
@Component({
  selector: 'app-category-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent],
  templateUrl: './category.page.html',
  styleUrl: './category.page.scss',
})
export class CategoryPageComponent {

  /** Bound from the route, so a navigation re-runs the load without a manual subscription. */
  readonly code = input.required<string>();

  protected readonly context = inject(StoreContextService);
  private readonly api = inject(CatalogApi);
  private readonly wishlist = inject(WishlistStore);
  private readonly auth = inject(AuthStore);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  protected readonly category = signal<CategoryNode | null>(null);
  protected readonly breadcrumb = signal<readonly CategoryNode[]>([]);
  protected readonly products = signal<readonly ProductTile[]>([]);
  protected readonly total = signal<number | null>(null);
  protected readonly sort = signal('newest');
  /** The first, replacing fetch — shows the skeleton grid. */
  protected readonly loading = signal(true);
  /** A scroll-triggered fetch appending more — shows a small inline spinner instead. */
  protected readonly loadingMore = signal(false);
  protected readonly facets = signal<readonly Facet[]>([]);

  /** How many pages of PAGE_SIZE have been loaded so far; the next scroll fetches this one. */
  private nextPage = 0;

  /** More to fetch as long as fewer products are loaded than the result actually has. */
  protected readonly hasMore = computed(() => this.products().length < (this.total() ?? 0));

  /** Grid by default; a shopper's choice of list view is not worth persisting
   *  across a fresh visit, so this starts fresh on every load rather than
   *  reading from storage. */
  protected readonly layout = signal<'grid' | 'list'>('grid');

  /** What the customer has ticked, by attribute code. */
  private readonly filters = signal<Record<string, readonly string[]>>({});
  protected readonly priceMin = signal<number | null>(null);
  protected readonly priceMax = signal<number | null>(null);
  protected readonly minDiscountPercent = signal<number | null>(null);
  protected readonly discountPresets = DISCOUNT_PRESETS;

  protected readonly subcategories = computed(() => this.category()?.children ?? []);
  protected readonly skeletons = Array.from({ length: 8 }, (_, i) => i);
  protected readonly filterSections = computed<FilterSection[]>(() => buildFilterSections(this.facets()));

  /** Rendered only while there is more to load; an IntersectionObserver on it
   *  is what turns scrolling into the next fetch, with no button to click. */
  private readonly sentinel = viewChild<ElementRef<HTMLElement>>('sentinel');
  private observer: IntersectionObserver | null = null;

  constructor() {
    effect(() => {
      const code = this.code();
      this.sort();                 // re-run when the sort changes
      this.filters();              // and when a facet is ticked
      this.priceMin(); this.priceMax(); this.minDiscountPercent();
      void this.load(code, true);
    });

    // Drives the wishlist heart on every card; a signed-out shopper has
    // nothing to load, and the heart just stays unfilled for them.
    if (this.auth.isSignedIn()) void this.wishlist.loadDefault();

    // Browser-only: there is no scrolling during a server render, and an
    // observer with nothing to disconnect from would hold the renderer open.
    if (this.isBrowser) {
      effect(() => {
        const el = this.sentinel()?.nativeElement;
        this.observer?.disconnect();
        this.observer = null;
        if (!el) return;
        // A generous margin starts the fetch while the sentinel is still well
        // below the fold, so the next screen of products is usually already
        // there by the time scrolling reaches where they would have been.
        this.observer = new IntersectionObserver(
          entries => { if (entries[0]?.isIntersecting) this.loadMore(); },
          { rootMargin: '600px' });
        this.observer.observe(el);
      });
      inject(DestroyRef).onDestroy(() => this.observer?.disconnect());
    }
  }

  protected changeSort(event: Event): void {
    this.sort.set((event.target as HTMLSelectElement).value);
  }

  /**
   * Ticks or unticks one facet value.
   *
   * <p>Always returns to page 0: keeping the offset after narrowing the results
   * lands the customer past the end of a list that just got shorter, which reads
   * as "no products" for a filter that in fact matched several.
   */
  protected toggleFacet(attributeCode: string, valueCode: string): void {
    const current = this.filters()[attributeCode] ?? [];
    const next = current.includes(valueCode)
      ? current.filter(v => v !== valueCode)
      : [...current, valueCode];

    const updated = { ...this.filters() };
    if (next.length) updated[attributeCode] = next; else delete updated[attributeCode];
    this.filters.set(updated);
  }

  protected clearFilters(): void {
    this.filters.set({});
    this.priceMin.set(null);
    this.priceMax.set(null);
    this.minDiscountPercent.set(null);
  }

  protected readonly activeFilterCount = computed(() =>
    Object.values(this.filters()).reduce((total, values) => total + values.length, 0)
    + (this.priceMin() != null || this.priceMax() != null ? 1 : 0)
    + (this.minDiscountPercent() != null ? 1 : 0));

  protected applyPrice(minInput: HTMLInputElement, maxInput: HTMLInputElement): void {
    const min = minInput.value.trim();
    const max = maxInput.value.trim();
    this.priceMin.set(min ? Number(min) : null);
    this.priceMax.set(max ? Number(max) : null);
  }

  protected setDiscount(percent: number): void {
    // Picking the same band again clears it — a radio group with no way to
    // deselect traps a shopper who only meant to see what it looked like.
    this.minDiscountPercent.set(this.minDiscountPercent() === percent ? null : percent);
  }

  /** Fetches the next screen of products; the sentinel's observer is the only caller. */
  protected loadMore(): void {
    if (this.loading() || this.loadingMore() || !this.hasMore()) return;
    void this.load(this.code(), false);
  }

  protected setLayout(layout: 'grid' | 'list'): void {
    this.layout.set(layout);
  }

  private async load(code: string, replace: boolean): Promise<void> {
    // The category and breadcrumb are the page's own identity, not the
    // result page's — they only need fetching on a genuinely new category,
    // never on a scroll-triggered fetch of more of the same one.
    const isNewCategory = replace && code !== this.category()?.code;
    if (replace) { this.loading.set(true); this.nextPage = 0; }
    else this.loadingMore.set(true);

    try {
      if (isNewCategory) {
        const [category, trail] = await Promise.all([
          this.api.category(code), this.api.breadcrumb(code),
        ]);
        this.category.set(category);
        this.breadcrumb.set(trail);
      }

      const result = await this.api.products(code, {
        sort: this.sort(), page: this.nextPage, size: PAGE_SIZE, filters: this.filters(),
        priceMin: this.priceMin() ?? undefined, priceMax: this.priceMax() ?? undefined,
        minDiscountPercent: this.minDiscountPercent() ?? undefined,
      });
      const tiles = result.items.map(item => this.toTile(item));

      this.products.set(replace ? tiles : [...this.products(), ...tiles]);
      this.total.set(result.totalItems);
      this.facets.set(result.facets);
      this.nextPage = result.page + 1;
    } finally {
      if (replace) this.loading.set(false); else this.loadingMore.set(false);
    }
  }

  /** Maps the API's listing item onto the tile the card renders. */
  private toTile(item: ProductListItem): ProductTile {
    return {
      code: item.code,
      name: item.name,
      brand: item.brandName,
      imageUrl: item.imageUrl ?? '',
      price: {
        from: item.priceFrom, to: item.priceTo, highestMrp: item.highestMrp,
        currency: 'INR', varies: item.priceVaries,
      },
      swatches: item.swatches,
      badge: null,
      rating: item.averageRating,
      reviewCount: item.reviewCount,
    };
  }

  protected categoryHref(node: CategoryNode): string {
    return `/${this.context.market().urlPrefix}/c/${node.code}`;
  }
}
