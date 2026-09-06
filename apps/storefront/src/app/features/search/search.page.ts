import { Component, ChangeDetectionStrategy, inject, signal, computed, effect,
  viewChild, ElementRef, PLATFORM_ID, DestroyRef } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductCardComponent } from '../../shared/product-card/product-card';
import { StoreContextService } from '../../core/store-context';
import { Facet, ProductTile } from '../../core/catalog.models';
import { buildFilterSections, DISCOUNT_PRESETS, FilterSection } from '../../core/facet-order';
import { SearchApi, SearchHit, hitToTile } from './search.api';
import { WishlistStore } from '../wishlist/wishlist.store';
import { AuthStore } from '../user/auth.store';

/** How many results one fetch loads, whether the first screen or a scroll-triggered one. */
const PAGE_SIZE = 20;

/**
 * Search results.
 *
 * <p>The query, the sort and every ticked facet live in the URL rather than in
 * component state. A result page is the most shared page on a shop after the
 * product itself — "look at these" is a link, not a description — and state held
 * in the component survives neither the paste nor the back button. It also means
 * the server renders exactly what the link asks for.
 *
 * <p>Server-rendered for the same reason the product page is: this is a real
 * landing page for a customer following someone else's link, and it has to
 * arrive with results in it rather than a spinner.
 */
@Component({
  selector: 'app-search-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent],
  templateUrl: './search.page.html',
  styleUrl: './search.page.scss',
})
export class SearchPageComponent {

  /** Everything the server needs is a parameter; nothing else belongs in a search URL. */
  private static readonly RESERVED =
    new Set(['q', 'sort', 'page', 'size', 'priceMin', 'priceMax', 'minDiscountPercent']);

  /**
   * Parameters that ride along on a shared link without meaning anything here.
   *
   * <p>The server already disregards what it does not recognise, so forwarding
   * these would not break a search. The damage is on this side: counted as
   * filters they make the page offer to "Clear 1" filter the customer never
   * set, and turn an empty result into "nothing matches those filters" when the
   * real answer is that the search term found nothing.
   */
  private static readonly TRACKING = /^(utm_|gclid|fbclid|mc_cid|mc_eid|ref$|igshid)/i;

  private readonly api = inject(SearchApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  protected readonly context = inject(StoreContextService);
  private readonly wishlist = inject(WishlistStore);
  private readonly auth = inject(AuthStore);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  private readonly params = toSignal(this.route.queryParamMap, { requireSync: true });

  protected readonly q = computed(() => this.params().get('q') ?? '');
  protected readonly sort = computed(() => this.params().get('sort') ?? 'relevance');
  protected readonly priceMin = computed(() => this.numberParam('priceMin'));
  protected readonly priceMax = computed(() => this.numberParam('priceMax'));
  protected readonly minDiscountPercent = computed(() => this.numberParam('minDiscountPercent'));
  protected readonly discountPresets = DISCOUNT_PRESETS;

  private numberParam(key: string): number | null {
    const raw = this.params().get(key);
    if (!raw) return null;
    const n = Number(raw);
    return Number.isFinite(n) ? n : null;
  }

  /**
   * Ticked facets, read straight off the URL.
   *
   * <p>Anything left after the reserved and tracking keys is treated as a facet
   * selection. The server ignores codes it does not know, so an unrecognised one
   * costs a harmless parameter rather than an error.
   */
  protected readonly filters = computed<Record<string, readonly string[]>>(() => {
    const map = this.params();
    const filters: Record<string, readonly string[]> = {};
    for (const key of map.keys) {
      if (SearchPageComponent.RESERVED.has(key)) continue;
      if (SearchPageComponent.TRACKING.test(key)) continue;
      const values = (map.get(key) ?? '').split(',').map(v => v.trim()).filter(Boolean);
      if (values.length) filters[key] = values;
    }
    return filters;
  });

  protected readonly hits = signal<readonly ProductTile[]>([]);
  protected readonly facets = signal<readonly Facet[]>([]);
  protected readonly total = signal<number | null>(null);
  protected readonly didYouMean = signal<string | null>(null);
  /** The first, replacing fetch — shows the skeleton grid. */
  protected readonly loading = signal(true);
  /** A scroll-triggered fetch appending more — shows a small inline spinner instead. */
  protected readonly loadingMore = signal(false);
  protected readonly failed = signal(false);
  protected readonly skeletons = Array.from({ length: 8 }, (_, i) => i);

  /** How many pages of PAGE_SIZE have been loaded so far; the next scroll fetches this one. */
  private nextPage = 0;

  /** More to fetch as long as fewer hits are loaded than the result actually has. */
  protected readonly hasMore = computed(() => this.hits().length < (this.total() ?? 0));

  /** Grid by default; not carried in the URL — a shared search link is about
   *  what was found, not how the sender happened to be looking at it. */
  protected readonly layout = signal<'grid' | 'list'>('grid');

  protected readonly activeFilterCount = computed(() =>
    Object.values(this.filters()).reduce((total, values) => total + values.length, 0)
    + (this.priceMin() != null || this.priceMax() != null ? 1 : 0)
    + (this.minDiscountPercent() != null ? 1 : 0));

  protected readonly filterSections = computed<FilterSection[]>(() => buildFilterSections(this.facets()));

  /** Rendered only while there is more to load; an IntersectionObserver on it
   *  is what turns scrolling into the next fetch, with no button to click. */
  private readonly sentinel = viewChild<ElementRef<HTMLElement>>('sentinel');
  private observer: IntersectionObserver | null = null;

  constructor() {
    // Re-runs on any URL change: a new query, a different sort, or a ticked
    // facet — all of it is the URL's to own, and every one of them starts a
    // fresh result set rather than continuing the old one.
    effect(() => {
      void this.load(this.currentRequest(), true);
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
        // below the fold, so the next screen of results is usually already
        // there by the time scrolling reaches where they would have been.
        this.observer = new IntersectionObserver(
          entries => { if (entries[0]?.isIntersecting) this.loadMore(); },
          { rootMargin: '600px' });
        this.observer.observe(el);
      });
      inject(DestroyRef).onDestroy(() => this.observer?.disconnect());
    }
  }

  /** Every signal a fetch depends on, read together so an effect and a
   *  scroll-triggered reload always build the identical request. */
  private currentRequest() {
    return {
      q: this.q(), sort: this.sort(), filters: this.filters(),
      priceMin: this.priceMin() ?? undefined, priceMax: this.priceMax() ?? undefined,
      minDiscountPercent: this.minDiscountPercent() ?? undefined,
    };
  }

  private async load(
    request: { q: string; sort: string; filters: Record<string, readonly string[]>;
              priceMin?: number; priceMax?: number; minDiscountPercent?: number },
    replace: boolean,
  ): Promise<void> {

    if (replace) { this.loading.set(true); this.nextPage = 0; }
    else this.loadingMore.set(true);
    this.failed.set(false);
    try {
      const results = await this.api.search({ ...request, page: this.nextPage, size: PAGE_SIZE });
      const tiles = results.hits.map(hit => this.toTile(hit));

      this.hits.set(replace ? tiles : [...this.hits(), ...tiles]);
      this.facets.set(results.facets);
      this.total.set(results.totalHits);
      this.didYouMean.set(results.didYouMean);
      this.nextPage = results.page + 1;
    } catch {
      this.failed.set(true);
      if (replace) this.hits.set([]);
    } finally {
      if (replace) this.loading.set(false); else this.loadingMore.set(false);
    }
  }

  /** Fetches the next screen of results; the sentinel's observer is the only caller. */
  protected loadMore(): void {
    if (this.loading() || this.loadingMore() || !this.hasMore()) return;
    void this.load(this.currentRequest(), false);
  }

  protected setLayout(layout: 'grid' | 'list'): void {
    this.layout.set(layout);
  }

  protected changeSort(event: Event): void {
    this.go({ sort: (event.target as HTMLSelectElement).value });
  }

  /**
   * Ticks or unticks one facet value.
   *
   * <p>Navigating rather than mutating: the URL is the state, so this is the
   * only way the back button can undo a filter.
   */
  protected toggleFacet(attributeCode: string, valueCode: string): void {
    const current = this.filters()[attributeCode] ?? [];
    const next = current.includes(valueCode)
      ? current.filter(value => value !== valueCode)
      : [...current, valueCode];

    this.go({ [attributeCode]: next.length ? next.join(',') : null });
  }

  protected clearFilters(): void {
    const cleared: Record<string, null> = {};
    for (const code of Object.keys(this.filters())) cleared[code] = null;
    this.go({ ...cleared, priceMin: null, priceMax: null, minDiscountPercent: null });
  }

  protected applyPrice(minInput: HTMLInputElement, maxInput: HTMLInputElement): void {
    const min = minInput.value.trim();
    const max = maxInput.value.trim();
    this.go({ priceMin: min || null, priceMax: max || null });
  }

  protected setDiscount(percent: number): void {
    // Picking the same band again clears it — a radio group with no way to
    // deselect traps a shopper who only meant to see what it looked like.
    this.go({ minDiscountPercent: this.minDiscountPercent() === percent ? null : String(percent) });
  }

  /** Searches for the suggestion, which is a product name rather than a spelling fix. */
  protected searchFor(term: string): void {
    const cleared: Record<string, null> = {};
    for (const code of Object.keys(this.filters())) cleared[code] = null;
    this.go({ ...cleared, q: term });
  }

  private go(changes: Record<string, string | null>): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: changes,
      queryParamsHandling: 'merge',
    });
  }

  /** Maps an index hit onto the tile the shared card renders. */
  private toTile(hit: SearchHit): ProductTile {
    return hitToTile(hit, this.context.currency());
  }
}
