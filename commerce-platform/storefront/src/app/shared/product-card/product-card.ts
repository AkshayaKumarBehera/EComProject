import { Component, ChangeDetectionStrategy, input, inject, computed, signal, HostListener } from '@angular/core';
import { ProductTile } from '../../core/catalog.models';
import { StoreContextService } from '../../core/store-context';
import { PriceComponent } from '../price/price';
import { ProductApi, ProductDetail, SellableVariant } from '../../features/product/product.api';
import { CartStore } from '../../features/cart/cart.store';
import { WishlistStore } from '../../features/wishlist/wishlist.store';
import { AuthStore } from '../../features/user/auth.store';

/**
 * One product tile — or, in list view, one product row.
 *
 * <p>The image carries a fixed 3:4 aspect ratio and explicit dimensions so the
 * grid never reflows as photography loads — layout shift on a product grid is
 * both a ranking penalty and the reason people tap the wrong item.
 *
 * <p>The link carries the market prefix. Every route below the root is
 * `:market/...`, so a bare `/p/CODE` matches nothing and every tile on the site
 * led to an empty page.
 *
 * <p>Colour and size are not on the listing payload — a page of twenty tiles
 * would otherwise ship a full variant matrix for every one of them, most of
 * which nobody opens. "Add to bag" instead fetches this one product's full
 * detail (the same call the product page makes) only when the shopper
 * actually clicks it, and only once per card.
 */
@Component({
  selector: 'app-product-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PriceComponent],
  templateUrl: './product-card.html',
  styleUrl: './product-card.scss',
})
export class ProductCardComponent {
  readonly product = input.required<ProductTile>();
  /** Grid tile by default; a horizontal row when the shopper switches to list view. */
  readonly layout = input<'grid' | 'list'>('grid');

  private readonly context = inject(StoreContextService);
  private readonly api = inject(ProductApi);
  private readonly cart = inject(CartStore);
  private readonly wishlist = inject(WishlistStore);
  private readonly auth = inject(AuthStore);

  protected readonly href = computed(() =>
    `/${this.context.market().urlPrefix}/p/${this.product().code}`);

  protected readonly cartHref = computed(() =>
    `/${this.context.market().urlPrefix}/cart`);

  /** Checked against the default list only — a card has no "which list" of its own. */
  protected readonly saved = computed(() => this.wishlist.saved()(this.product().code, null));

  // ------------------------------------------------------------ add to bag

  protected readonly quickAddOpen = signal(false);
  protected readonly quickAddLoading = signal(false);
  protected readonly quickAddError = signal<string | null>(null);
  private readonly quickAddDetail = signal<ProductDetail | null>(null);
  /** What the shopper has picked so far, keyed by axis code — mirrors the product page's own picker. */
  protected readonly chosen = signal<Record<string, string>>({});
  protected readonly adding = signal(false);
  protected readonly added = signal(false);

  /** The axes this product varies by, each with its selectable, stock-aware values. */
  protected readonly axes = computed(() => {
    const variants = this.quickAddDetail()?.variants ?? [];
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
          inStock: variants.some(v =>
            v.axes[code] === value && v.inStock && this.matchesOtherAxes(v, code)),
        })),
      };
    });
  });

  /** The one variant matching every chosen axis, once all are chosen (or the product's only one). */
  protected readonly selectedVariant = computed(() => {
    const variants = this.quickAddDetail()?.variants ?? [];
    const picked = this.chosen();
    const codes = this.axes().map(a => a.code);
    if (codes.length === 0) return variants.length === 1 ? variants[0] : null;
    if (codes.some(code => !picked[code])) return null;
    return variants.find(v => codes.every(code => v.axes[code] === picked[code])) ?? null;
  });

  private matchesOtherAxes(variant: SellableVariant, exceptCode: string): boolean {
    const picked = this.chosen();
    return Object.entries(picked).every(([code, value]) =>
      code === exceptCode || variant.axes[code] === value);
  }

  /**
   * Fetches this product's variants on first click, then either adds straight
   * to the bag (nothing left to choose) or opens the picker.
   */
  protected async onAddToBag(event: Event): Promise<void> {
    event.preventDefault();
    event.stopPropagation();
    if (this.adding()) return;

    if (!this.quickAddDetail()) {
      this.quickAddLoading.set(true);
      this.quickAddError.set(null);
      try {
        const detail = await this.api.detail(this.product().code);
        this.quickAddDetail.set(detail);
        const sellable = detail.variants.filter(v => v.inStock);
        if (sellable.length === 1) this.chosen.set({ ...sellable[0].axes });
      } catch {
        this.quickAddLoading.set(false);
        this.quickAddError.set('Could not load options. Please try again.');
        this.quickAddOpen.set(true);
        return;
      }
      this.quickAddLoading.set(false);
    }

    // Nothing to choose — no axes, or the picker already resolved to the one
    // in-stock variant — so a picker showing one pre-picked option would be a
    // click that exists only to be clicked.
    const variant = this.selectedVariant();
    if (this.axes().length === 0 && variant) {
      await this.addVariant(variant);
      return;
    }
    this.quickAddOpen.set(true);
  }

  protected closeQuickAdd(): void {
    this.quickAddOpen.set(false);
  }

  protected choose(axisCode: string, value: string): void {
    this.chosen.update(current => ({ ...current, [axisCode]: value }));
    this.quickAddError.set(null);
  }

  protected async confirmAdd(event: Event): Promise<void> {
    event.preventDefault();
    event.stopPropagation();
    const variant = this.selectedVariant();
    if (!variant?.inStock || this.adding()) return;
    await this.addVariant(variant);
  }

  private async addVariant(variant: SellableVariant): Promise<void> {
    this.adding.set(true);
    this.quickAddError.set(null);
    const ok = await this.cart.add(variant.id, 1);
    this.adding.set(false);
    if (ok) {
      this.added.set(true);
      this.quickAddOpen.set(false);
      setTimeout(() => this.added.set(false), 2000);
    } else {
      this.quickAddError.set(this.cart.error() ?? 'We could not add that to your bag.');
    }
  }

  /** Same wording as the product page's own button — including that a
   *  successful add does not change it. Confirmation is a separate line
   *  there, not a relabelled button, and the card matches that rather than
   *  inventing its own "Added" state. */
  protected buttonLabel(): string {
    if (this.quickAddLoading() || this.adding()) return 'Adding…';
    return 'Add to bag';
  }

  protected prompt(): string {
    const missing = this.axes().filter(a => !this.chosen()[a.code]).map(a => this.label(a.code));
    return missing.length ? `Select ${missing.join(' and ').toLowerCase()}` : 'Add to bag';
  }

  /** Same overrides as the product page's picker — codes are data, labels are copy. */
  protected label(code: string): string {
    const overrides: Record<string, string> = {
      color: 'Colour',
      size: 'Size',
      'navy-blue': 'Navy blue',
      'off-white': 'Off white',
      'FREE-SIZE': 'Free Size',
    };
    return overrides[code] ?? code.replace(/[-_]/g, ' ').replace(/^./, c => c.toUpperCase());
  }

  /** A popover closes on an outside click, the same as any menu would. */
  @HostListener('document:click', ['$event'])
  protected onDocumentClick(event: MouseEvent): void {
    if (!this.quickAddOpen()) return;
    if (!(event.target as HTMLElement).closest('.quick-add')) this.closeQuickAdd();
  }

  // ------------------------------------------------------------- wishlist

  /**
   * Flips the heart. A card has no "save to which list" picker of its own —
   * that choice belongs to the product page, where there is room for one —
   * so this always targets the default list, the same list the heart icon
   * reflects.
   */
  protected async toggleWishlist(event: Event): Promise<void> {
    event.preventDefault();
    event.stopPropagation();
    if (!this.auth.isSignedIn()) {
      location.href = `/${this.context.market().urlPrefix}/sign-in`;
      return;
    }
    await this.wishlist.toggleDefault(this.product().code, null);
  }
}
