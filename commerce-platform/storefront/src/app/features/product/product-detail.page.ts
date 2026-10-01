import { Component, ChangeDetectionStrategy, inject, input, signal, computed, effect, DestroyRef, REQUEST, HostListener } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Title, Meta } from '@angular/platform-browser';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductRailComponent } from '../../shared/product-rail/product-rail';
import { StoreContextService } from '../../core/store-context';
import { formatMoney, discountPercent } from '../../core/money';
import { ProductTile, productListItemToTile } from '../../core/catalog.models';
import { CatalogApi } from '../../core/catalog.api';
import { RecentlyViewedService } from '../../core/recently-viewed';
import { ProductApi, ProductDetail, SellableVariant, MediaView, SelectedSkuPrice } from './product.api';
import { SearchApi, hitToTile } from '../search/search.api';
import { WishlistStore } from '../wishlist/wishlist.store';
import { WishlistSummary } from '../wishlist/wishlist.models';
import { AuthStore } from '../user/auth.store';
import { CartStore } from '../cart/cart.store';
import { ProductReviewsComponent } from '../review/product-reviews';
import { ResponsiveMediaComponent } from '../../shared/responsive-media/responsive-media';

/**
 * The product page.
 *
 * <p>Server-rendered: this is where organic search lands, and the content —
 * name, price, description, attributes — is exactly what needs to be crawlable.
 *
 * <p>The size picker is the part that earns its complexity. A sold-out size is
 * shown and disabled rather than hidden, because a customer who cannot find
 * their size assumes the shop does not carry it; one who sees it greyed out
 * knows it exists and may come back.
 */
@Component({
  selector: 'app-product-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, SiteHeaderComponent, SiteFooterComponent, ProductReviewsComponent,
            ProductRailComponent, ResponsiveMediaComponent],
  templateUrl: './product-detail.page.html',
  styleUrl: './product-detail.page.scss',
})
export class ProductDetailPageComponent {

  readonly code = input.required<string>();

  private readonly api = inject(ProductApi);
  private readonly search = inject(SearchApi);
  private readonly context = inject(StoreContextService);
  private readonly wishlist = inject(WishlistStore);
  private readonly auth = inject(AuthStore);
  private readonly cart = inject(CartStore);
  private readonly recentlyViewedStore = inject(RecentlyViewedService);
  private readonly catalog = inject(CatalogApi);
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);
  private readonly document = inject(DOCUMENT);
  /** Present only on the server; it is how a render learns its own origin. */
  private readonly request = inject(REQUEST, { optional: true });

  protected readonly detail = signal<ProductDetail | null>(null);
  protected readonly error = signal(false);
  protected readonly selectedPrice = signal<SelectedSkuPrice | null>(null);

  /**
   * Why there is no exact price on screen.
   *
   * <p>Three different things used to look identical to a shopper: the price is
   * still loading, this SKU genuinely has no price here, and the request failed.
   * All three rendered as a missing price block and a dead Add to bag button,
   * with nothing said and nothing to do about it. Failing closed on price is
   * right; failing silently is not.
   */
  protected readonly priceState =
    signal<'idle' | 'loading' | 'ready' | 'unpriced' | 'failed'>('idle');

  /** What the customer has picked so far, keyed by axis code. */
  protected readonly chosen = signal<Record<string, string>>({});

  /**
   * The axes this product actually varies by, each with its selectable values.
   *
   * <p>Derived from the data rather than assumed. Axes are per category — a
   * kurta has colour and size, a saree may have neither — and hard-coding "size"
   * silently hid the picker entirely on every colour-only product.
   *
   * <p>A value is offered when some variant carrying it is in stock *given the
   * other choices already made*, so picking navy correctly greys out the sizes
   * that navy is sold out in.
   */
  protected readonly axes = computed(() => {
    const variants = this.detail()?.variants ?? [];
    const codes: string[] = [];
    for (const variant of variants) {
      for (const code of Object.keys(variant.axes)) {
        if (!codes.includes(code)) codes.push(code);
      }
    }

    return codes.map(code => {
      const seen: string[] = [];
      for (const variant of variants) {
        const value = variant.axes[code];
        if (value && !seen.includes(value)) seen.push(value);
      }
      return {
        code,
        options: seen.map(value => ({
          value,
          inStock: variants.some(variant =>
            variant.axes[code] === value && variant.inStock
            && this.matchesOtherAxes(variant, code)),
        })),
      };
    });
  });

  /**
   * The one variant matching every chosen axis value, once all are chosen.
   *
   * <p>A product with no axes at all — a free-size saree — resolves to its
   * single variant rather than to nothing. Treating "no axes" as "nothing
   * chosen" left the button permanently disabled on every such product: the
   * picker correctly showed no chips, and the page was quietly unbuyable.
   */
  protected readonly selected = computed(() => {
    const variants = this.detail()?.variants ?? [];
    const picked = this.chosen();
    const codes = this.axes().map(a => a.code);
    if (codes.length === 0) return variants.length === 1 ? variants[0] : null;
    if (codes.some(code => !picked[code])) return null;
    return variants.find(variant =>
      codes.every(code => variant.axes[code] === picked[code])) ?? null;
  });

  /** Only ever true for an authoritative price; the style range is not one. */
  protected readonly canAddToBag = computed(() =>
    !!this.selected()?.inStock && this.priceState() === 'ready' && !this.adding());

  /** Exact authoritative SKU price once a variant is selected; otherwise the style range. */
  protected readonly displayPrice = computed(() => {
    const selected = this.selected();
    if (!selected) return this.detail()?.price ?? null;
    const exact = this.selectedPrice();
    if (!exact || exact.variantId !== selected.id) return null;
    return {
      from: exact.sellingPrice,
      to: exact.sellingPrice,
      highestMrp: exact.listPrice,
      currency: exact.currency,
      varies: false,
    };
  });

  protected prompt(): string {
    const missing = this.axes().filter(a => !this.chosen()[a.code]).map(a => this.label(a.code));
    return missing.length ? `Select ${missing.join(' and ').toLowerCase()}` : 'Add to bag';
  }

  private matchesOtherAxes(variant: SellableVariant, exceptCode: string): boolean {
    const picked = this.chosen();
    return Object.entries(picked).every(([code, value]) =>
      code === exceptCode || variant.axes[code] === value);
  }

  constructor() {
    effect(() => { void this.load(this.code()); });
    // Photography follows the chosen colourway; see loadGallery.
    effect(() => { void this.loadGallery(this.selected()?.id ?? null); });
    // Title, description and the Product record a crawler reads.
    effect(() => { this.describe(this.detail()); });

    // The heart button's filled state, and the save-to-list picker's options,
    // depend on these; nothing else on the site currently loads them, and a
    // signed-out visitor has nothing to load.
    if (this.auth.isSignedIn()) {
      void this.wishlist.loadDefault();
      void this.wishlist.loadLists();
    }

    inject(DestroyRef).onDestroy(() => this.linkedData()?.remove());
  }

  private async load(code: string): Promise<void> {
    ++this.galleryRequest;
    this.detail.set(null);
    this.error.set(false);
    this.chosen.set({});
    this.selectedPrice.set(null);
    this.priceState.set('idle');
    this.similar.set([]);
    this.zoomOpen.set(false);
    this.sizeGuideOpen.set(false);
    this.galleries.clear();
    this.variantPrices.clear();
    try {
      const view = await this.api.detail(code);
      this.detail.set(view);
      this.galleries.set('', view.gallery);
      this.showGallery(view.gallery);

      // Preselect when only one variant can be bought — asking someone to choose
      // from a list of one is a step that exists only to be clicked.
      const sellable = view.variants.filter(v => v.inStock);
      if (sellable.length === 1) this.chosen.set({ ...sellable[0].axes });

      // Read before recording: a shopper should not see the page they are on
      // reflected back at them in their own "recently viewed" rail.
      // Read before recording, then resolved server-side: the rail's prices are
      // this market's, not whatever they were when each product was looked at.
      void this.loadRecentlyViewed(this.recentlyViewedStore.codes(view.product.code));
      this.recentlyViewedStore.record(view.product.code);

      void this.loadSimilar(view);
    } catch {
      this.error.set(true);
    }
  }

  // ------------------------------------------------------------- discovery

  /** Other products in the same leaf category — how a "similar" rail is built
   * without a merchandiser having to curate one by hand for every SKU. */
  protected readonly similar = signal<readonly ProductTile[]>([]);

  /** What this shopper looked at before landing here, most recent first. */
  protected readonly recentlyViewed = signal<readonly ProductTile[]>([]);


  /**
   * Labels for the curated rails.
   *
   * <p>Copy, so it lives here rather than on the server. A type with no label
   * still renders — under its own name — rather than vanishing, because a
   * merchandiser who curated something should see it even if this map was not
   * kept up to date.
   */
  private static readonly RAIL_LABELS: Readonly<Record<string, string>> = {
    COMPLETE_THE_LOOK: 'Complete the look',
    SIMILAR: 'Similar products',
    ACCESSORY: 'Accessories',
    CROSS_SELL: 'Often bought with',
    UP_SELL: 'You might also like',
  };

  /** Curated rails, as tiles, in the order the server sent them. */
  protected readonly curatedRails = computed(() => {
    const currency = this.context.currency();
    return (this.detail()?.recommendations ?? []).map(rail => ({
      type: rail.type,
      title: ProductDetailPageComponent.RAIL_LABELS[rail.type]
        ?? rail.type.toLowerCase().replace(/_/g, ' '),
      products: rail.products.map(item => productListItemToTile(item, currency)),
    }));
  });

  /**
   * Whether the derived "Similar products" rail should be shown.
   *
   * <p>A merchandiser who curated SIMILAR links meant them, so those win and the
   * category-derived rail stands down rather than showing a second rail with the
   * same heading. With nothing curated, the derived one is still better than no
   * rail at all.
   */
  protected readonly showDerivedSimilar = computed(() =>
    !this.curatedRails().some(rail => rail.type === 'SIMILAR'));

  private async loadSimilar(view: ProductDetail): Promise<void> {
    // The breadcrumb is the trail from root to this product's own category, so
    // its last entry is that category — see DefaultCatalogNavigationService.
    const category = view.breadcrumb.at(-1)?.code;
    if (!category) return;

    try {
      const results = await this.search.search({
        q: '', sort: 'relevance', page: 0, filters: {}, category, size: 9,
      });
      this.similar.set(
        results.hits
          .filter(hit => hit.code !== view.product.code)
          .slice(0, 8)
          .map(hit => hitToTile(hit, this.context.currency())));
    } catch {
      // A missing rail is not worth alarming a shopper who came here to buy.
      this.similar.set([]);
    }
  }

  /**
   * Resolves the remembered codes into priced tiles.
   *
   * <p>A failure empties the rail rather than showing it half-priced. It is a
   * convenience strip below the fold; nothing about the purchase depends on it,
   * and a tile with no price is worse than no tile.
   */
  private async loadRecentlyViewed(codes: readonly string[]): Promise<void> {
    if (!codes.length) { this.recentlyViewed.set([]); return; }
    try {
      const page = await this.catalog.byCodes(codes);
      this.recentlyViewed.set(
        page.items.map(item => productListItemToTile(item, this.context.currency())));
    } catch {
      this.recentlyViewed.set([]);
    }
  }

  // ---------------------------------------------------------------- gallery

  protected readonly gallery = signal<readonly MediaView[]>([]);

  /** Which image the main frame is showing; the thumbnails set it. */
  protected readonly activeImage = signal(0);

  /** The image in the main frame, never out of range of the current gallery. */
  protected readonly activeMedia = computed(() =>
    this.gallery()[this.activeImage()] ?? this.gallery()[0] ?? null);

  /** Per-variant galleries already fetched, keyed by variant id ('' = product). */
  private readonly galleries = new Map<string, readonly MediaView[]>();
  private readonly variantPrices = new Map<string, SelectedSkuPrice | null>();

  /** Guards against a slow response for a colourway the customer left behind. */
  private galleryRequest = 0;

  /**
   * Swaps the photography to match the chosen variant.
   *
   * <p>Merchandising attaches images per variant — the teal kurti is
   * photographed in teal — and showing the maroon shot next to a teal chip is
   * how a return gets started. The server resolves this: asking for a variant
   * returns its images, falling back to the product-level set when it has none
   * of its own.
   *
   * Refreshes photography and the selected SKU's authoritative price together.
   */
  private async loadGallery(variantId: string | null): Promise<void> {
    const token = ++this.galleryRequest;
    const view = this.detail();
    if (!view) return;

    if (!variantId) {
      this.selectedPrice.set(null);
      this.priceState.set('idle');
      const base = this.galleries.get('');
      if (base) this.showGallery(base);
      return;
    }
    const cached = this.galleries.get(variantId);
    if (cached && this.variantPrices.has(variantId)) {
      this.showGallery(cached);
      const price = this.variantPrices.get(variantId) ?? null;
      this.selectedPrice.set(price);
      this.priceState.set(price ? 'ready' : 'unpriced');
      return;
    }

    // Clear the previous SKU's amount while the authoritative price is loading;
    // showing it beside a newly selected size would be a cross-SKU pricing bug.
    this.selectedPrice.set(null);
    this.priceState.set('loading');

    try {
      const fresh = await this.api.detail(view.product.code, variantId);
      // A colour picked while this was in flight owns the page now. Its own
      // request will set the state; this one must not speak for it.
      if (token !== this.galleryRequest) return;
      this.galleries.set(variantId, fresh.gallery);
      this.variantPrices.set(variantId, fresh.selectedPrice);
      this.showGallery(fresh.gallery);
      this.selectedPrice.set(fresh.selectedPrice);
      this.priceState.set(fresh.selectedPrice ? 'ready' : 'unpriced');
    } catch {
      if (token !== this.galleryRequest) return;
      // Nothing is cached, so choosing this variant again retries rather than
      // serving the failure back from memory.
      this.priceState.set('failed');
      // The photography already on screen stays: a blank frame is worse than a
      // generic one. The price is different — the shopper is told, and offered
      // the retry below, because a missing price with no explanation reads as a
      // broken shop.
    }
  }

  /** Re-asks for the selected SKU's price after a failure. */
  protected retryPrice(): void {
    const selected = this.selected();
    if (selected) void this.loadGallery(selected.id);
  }

  private showGallery(images: readonly MediaView[]): void {
    this.gallery.set(images);
    this.activeImage.set(0);
  }

  protected show(index: number): void {
    this.activeImage.set(index);
  }

  // -------------------------------------------------------------- zoom

  /**
   * Whether the full-size lightbox is open.
   *
   * <p>The frame already shows the 'zoom' rendition — the same one this reuses
   * — but forced into the page's 3:4 box with `object-fit: cover`, which crops
   * most of it away. The lightbox is the only place a shopper can actually see
   * the whole image, which matters most for exactly the detail (an embroidery
   * pattern, a print) that made them want to look closer in the first place.
   */
  protected readonly zoomOpen = signal(false);

  protected openZoom(): void {
    if (this.gallery().length) this.zoomOpen.set(true);
  }

  protected closeZoom(): void {
    this.zoomOpen.set(false);
  }

  /** Escape closes regardless of what has focus — a shopper who just tapped
   * the image has not necessarily tabbed to a control inside the lightbox. */
  @HostListener('document:keydown.escape')
  protected onEscapeKey(): void {
    this.zoomOpen.set(false);
    this.sizeGuideOpen.set(false);
    this.closeSaveMenu();
  }

  /** A popover closes on an outside click, the same as any menu would. */
  @HostListener('document:click', ['$event'])
  protected onDocumentClick(event: MouseEvent): void {
    if (!this.saveMenuOpen()) return;
    if (!(event.target as HTMLElement).closest('.save-wrap')) this.closeSaveMenu();
  }

  // -------------------------------------------------------------- sizing

  protected readonly sizeGuideOpen = signal(false);

  /**
   * Whether a size chart means anything for this product.
   *
   * <p>A saree's only size is FREE-SIZE — there is nothing to measure against,
   * and a "Size guide" link on an unstitched length of fabric would send a
   * shopper to a chest-and-waist table that does not apply to what they are
   * looking at.
   */
  protected showsSizeGuide(axisCode: string, options: readonly { value: string }[]): boolean {
    return axisCode === 'size' && !options.every(o => o.value === 'FREE-SIZE');
  }

  protected openSizeGuide(): void {
    this.sizeGuideOpen.set(true);
  }

  protected closeSizeGuide(): void {
    this.sizeGuideOpen.set(false);
  }

  // ------------------------------------------------------------------- bag

  protected readonly adding = signal(false);
  protected readonly added = signal(false);
  protected readonly addFailed = signal<string | null>(null);

  /**
   * Adds the chosen variant to the bag.
   *
   * <p>Confirms in place rather than navigating away. Bouncing a customer to the
   * cart after every add is the single most reliable way to end a browsing
   * session early.
   */
  protected async addToBag(): Promise<void> {
    const variant = this.selected();
    // Guarded here as well as on the button: without an authoritative price this
    // page cannot say what the shopper is agreeing to pay, and the cart would
    // resolve its own figure behind a screen showing nothing.
    if (!this.canAddToBag() || !variant) return;

    this.adding.set(true);
    this.addFailed.set(null);
    const ok = await this.cart.add(variant.id, 1);
    this.adding.set(false);

    if (ok) {
      this.added.set(true);
      setTimeout(() => this.added.set(false), 2500);
    } else {
      // The store knows why — a sold-out variant reads differently from a
      // network failure, and "something went wrong" tells a customer neither.
      this.addFailed.set(this.cart.error() ?? 'We could not add that to your bag.');
    }
  }

  /** Reads the state the button is in, so the template holds no logic. */
  protected buttonLabel(): string {
    if (this.adding()) return 'Adding\u2026';
    return this.selected() ? 'Add to bag' : this.prompt();
  }

  protected choose(axisCode: string, value: string): void {
    this.chosen.update(current => ({ ...current, [axisCode]: value }));
    this.addFailed.set(null);
  }

  // -------------------------------------------------------------- metadata

  /**
   * What a crawler and a shared link see.
   *
   * <p>This page renders on the server so its content can be indexed, which only
   * pays off if the title and description describe the product rather than the
   * application. The JSON-LD is what puts price, availability and rating into a
   * search result — the fields a shopper compares before clicking.
   */
  private describe(view: ProductDetail | null): void {
    if (!view) return;

    const name = view.copy?.name ?? view.product.name;
    const description = view.copy?.summary ?? view.copy?.description ?? name;

    this.title.setTitle(`${name} — Kalā`);
    this.meta.updateTag({ name: 'description', content: description.slice(0, 300) });
    this.meta.updateTag({ property: 'og:title', content: name });
    this.meta.updateTag({ property: 'og:description', content: description.slice(0, 300) });
    this.meta.updateTag({ property: 'og:type', content: 'product' });

    const image = this.gallery()[0]?.url;
    if (image) this.meta.updateTag({ property: 'og:image', content: this.absolute(image) });

    this.writeLinkedData(view, name);
  }

  private writeLinkedData(view: ProductDetail, name: string): void {
    const offer = view.price && {
      '@type': 'Offer',
      price: view.price.from,
      priceCurrency: view.price.currency,
      availability: view.variants.some(v => v.inStock)
        ? 'https://schema.org/InStock'
        : 'https://schema.org/OutOfStock',
    };

    const rating = view.rating.average !== null && view.rating.reviewCount > 0 && {
      '@type': 'AggregateRating',
      ratingValue: view.rating.average,
      reviewCount: view.rating.reviewCount,
    };

    const data = {
      '@context': 'https://schema.org',
      '@type': 'Product',
      name,
      sku: view.product.code,
      ...(view.copy?.description ? { description: view.copy.description } : {}),
      ...(this.gallery().length
        ? { image: this.gallery().map(m => this.absolute(m.url)) } : {}),
      ...(offer ? { offers: offer } : {}),
      ...(rating ? { aggregateRating: rating } : {}),
    };

    // Reuse the element the server rendered rather than appending a second one
    // when the browser takes over.
    let script = this.linkedData();
    if (!script) {
      script = this.document.createElement('script');
      script.id = 'product-ld';
      script.type = 'application/ld+json';
      this.document.head.appendChild(script);
    }
    script.textContent = JSON.stringify(data);
  }

  /**
   * Resolves a media path against the origin serving this page.
   *
   * <p>The rest of the storefront uses the server's relative URLs as they are,
   * and a browser resolves them correctly. A link-preview scraper and a
   * rich-result parser do not: they read the value literally, and `/media/...`
   * points at nothing once it leaves this host. The request carries the origin
   * on the server; `location` does in the browser.
   */
  private absolute(url: string): string {
    if (!url.startsWith('/')) return url;
    const base = this.request?.url ?? this.document.defaultView?.location.href;
    return base ? new URL(url, base).href : url;
  }

  private linkedData(): HTMLScriptElement | null {
    return this.document.getElementById('product-ld') as HTMLScriptElement | null;
  }

  // ------------------------------------------------------------------ copy

  /** Fit verdicts are stable codes; the words are ours to change. */
  protected fitLabel(verdict: string | null): string | null {
    switch (verdict) {
      case 'RUNS_SMALL':   return 'Most say it runs small';
      case 'RUNS_LARGE':   return 'Most say it runs large';
      case 'TRUE_TO_SIZE': return 'Most say it is true to size';
      default:             return null;
    }
  }

  /**
   * Jumps to the reviews section without leaving the page.
   *
   * <p>`scrollIntoView` rather than a `#reviews` anchor link: an anchor
   * changes the URL fragment, which puts a stop in the back-button history a
   * shopper never asked for just to glance at what people said about the fit.
   */
  protected scrollToReviews(): void {
    this.document.getElementById('reviews')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  protected categoryHref(code: string): string {
    return this.context.path('c', code);
  }

  protected productHref(code: string): string {
    return this.context.path('p', code);
  }

  protected cartHref(): string {
    return this.context.path('cart');
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.context.currency(), this.context.locale());
  }

  protected highestMrp(price: { from: number; highestMrp: number | null }): number | null {
    return price.highestMrp && price.highestMrp > price.from ? price.highestMrp : null;
  }

  protected saving(price: { from: number; highestMrp: number | null }): number | null {
    return discountPercent(price.from, price.highestMrp);
  }

  protected saved(view: ProductDetail): boolean {
    return this.wishlist.saved()(view.product.code, this.selected()?.id ?? null);
  }

  // -------------------------------------------------------- save to a list

  protected readonly saveMenuOpen = signal(false);
  protected readonly savingToList = signal<string | null>(null);
  protected readonly creatingList = signal(false);
  protected newListName = '';

  protected readonly wishlists = this.wishlist.lists;

  /** Opens the "save to…" picker rather than saving straight to the default list. */
  protected openSaveMenu(): void {
    if (!this.auth.isSignedIn()) {
      location.href = this.context.path('sign-in');
      return;
    }
    this.creatingList.set(false);
    this.saveMenuOpen.set(!this.saveMenuOpen());
  }

  protected closeSaveMenu(): void {
    this.saveMenuOpen.set(false);
    this.creatingList.set(false);
  }

  protected async saveTo(view: ProductDetail, list: WishlistSummary): Promise<void> {
    if (this.savingToList()) return;
    this.savingToList.set(list.id);
    const variantId = this.selected()?.id ?? null;
    // The default list keeps its own signal (`add`) so the heart button's
    // filled state — checked against that signal, not the picker's list —
    // updates immediately when that is where the customer chose to save.
    if (list.defaultList) await this.wishlist.add(view.product.code, variantId);
    else await this.wishlist.addToList(list.id, view.product.code, variantId);
    this.savingToList.set(null);
    this.closeSaveMenu();
  }

  protected startCreateList(): void {
    this.newListName = '';
    this.creatingList.set(true);
  }

  protected async submitCreateList(view: ProductDetail): Promise<void> {
    const name = this.newListName.trim();
    if (!name) return;
    const created = await this.wishlist.createList(name);
    if (created) await this.saveTo(view, created);
  }

  /**
   * Turns an internal code into something a customer should read.
   *
   * <p>The overrides exist because the seed vocabulary is American (`color`)
   * while the rest of the storefront copy is British, and because
   * `bottom-wear` capitalised naively reads "Bottom-wear". Codes are data;
   * labels are copy, and they are allowed to differ.
   */
  protected label(code: string): string {
    const overrides: Record<string, string> = {
      color: 'Colour',
      size: 'Size',
      'navy-blue': 'Navy blue',
      'off-white': 'Off white',
      // Stored shouty-kebab (unlike the lowercase colour vocabulary) because it
      // came from the size axis's pre-existing seed data — the fallback below
      // would otherwise print "FREE SIZE" in full caps.
      'FREE-SIZE': 'Free Size',
    };
    return overrides[code]
      ?? code.replace(/[-_]/g, ' ').replace(/^./, c => c.toUpperCase());
  }
}
