import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ProductDetailPageComponent } from './product-detail.page';
import { ProductApi, ProductDetail, SellableVariant, MediaView } from './product.api';
import { CartStore } from '../cart/cart.store';

/**
 * The variant picker.
 *
 * <p>These exist because this logic was wrong once. The picker originally read
 * `axes['size']` directly, which rendered nothing at all on a product that
 * varies only by colour — a whole category silently unbuyable, with no error
 * anywhere. Deriving the axes from the data is the fix; these tests are what
 * stop it regressing.
 */
describe('product detail — variant picker', () => {

  const variant = (sku: string, axes: Record<string, string>,
                   available: number): SellableVariant =>
    ({ id: sku, sku, axes, available, inStock: available > 0 });

  const detail = (variants: SellableVariant[]): ProductDetail => ({
    product: { id: 'p1', code: 'KURTA-001', name: 'Chikankari kurta', status: 'ACTIVE', gender: null },
    copy: { name: 'Chikankari kurta', summary: null, description: null },
    breadcrumb: [],
    price: { from: 1299, to: 1299, highestMrp: 2199, currency: 'INR', varies: false },
    rating: { average: null, reviewCount: 0, distribution: {},
              fitVerdict: null, fitResponses: 0 },
    variants, attributes: [], gallery: [], recommendations: [], selectedPrice: null,
  });

  let component: ProductDetailPageComponent;

  const build = (view: ProductDetail) => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: ProductApi, useValue: { detail: async () => view } },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetailPageComponent);
    fixture.componentRef.setInput('code', 'KURTA-001');
    component = fixture.componentInstance;
    return fixture;
  };

  const internals = () => component as unknown as {
    detail: { set: (v: ProductDetail) => void };
    chosen: { set: (v: Record<string, string>) => void };
    axes: () => { code: string; options: { value: string; inStock: boolean }[] }[];
    selected: () => SellableVariant | null;
    prompt: () => string;
    label: (code: string) => string;
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('derives the picker from whichever axes the product actually has', () => {
    build(detail([
      variant('K-NAVY', { color: 'navy-blue' }, 5),
      variant('K-MAROON', { color: 'maroon' }, 0),
    ]));
    internals().detail.set(detail([
      variant('K-NAVY', { color: 'navy-blue' }, 5),
      variant('K-MAROON', { color: 'maroon' }, 0),
    ]));

    const axes = internals().axes();
    expect(axes).toHaveLength(1);
    expect(axes[0].code).toBe('color');
    expect(axes[0].options.map(o => o.value)).toEqual(['navy-blue', 'maroon']);
  });

  it('shows a sold-out value rather than hiding it', () => {
    build(detail([]));
    internals().detail.set(detail([
      variant('K-NAVY', { color: 'navy-blue' }, 5),
      variant('K-MAROON', { color: 'maroon' }, 0),
    ]));

    // A missing option reads as "not stocked at all"; a disabled one reads as
    // "exists, come back later".
    const options = internals().axes()[0].options;
    expect(options.find(o => o.value === 'maroon')!.inStock).toBe(false);
    expect(options.find(o => o.value === 'navy-blue')!.inStock).toBe(true);
  });

  it('handles two axes and narrows the second by the first', () => {
    build(detail([]));
    internals().detail.set(detail([
      variant('K-NAVY-S', { color: 'navy-blue', size: 'S' }, 3),
      variant('K-NAVY-M', { color: 'navy-blue', size: 'M' }, 0),
      variant('K-RED-M',  { color: 'maroon',    size: 'M' }, 4),
    ]));

    internals().chosen.set({ color: 'navy-blue' });
    const sizes = internals().axes().find(a => a.code === 'size')!.options;

    // M exists, but not in navy — so it must be offered as unavailable rather
    // than as a choice that fails after the fact.
    expect(sizes.find(o => o.value === 'S')!.inStock).toBe(true);
    expect(sizes.find(o => o.value === 'M')!.inStock).toBe(false);
  });

  it('resolves a variant only once every axis is chosen', () => {
    build(detail([]));
    internals().detail.set(detail([
      variant('K-NAVY-S', { color: 'navy-blue', size: 'S' }, 3),
      variant('K-NAVY-M', { color: 'navy-blue', size: 'M' }, 2),
    ]));

    internals().chosen.set({ color: 'navy-blue' });
    expect(internals().selected()).toBeNull();

    internals().chosen.set({ color: 'navy-blue', size: 'M' });
    expect(internals().selected()?.sku).toBe('K-NAVY-M');
  });

  it('names the axes still missing, so the button says what to do', () => {
    build(detail([]));
    internals().detail.set(detail([
      variant('K-NAVY-S', { color: 'navy-blue', size: 'S' }, 3),
    ]));

    internals().chosen.set({});
    expect(internals().prompt()).toBe('Select colour and size');

    internals().chosen.set({ color: 'navy-blue' });
    expect(internals().prompt()).toBe('Select size');
  });

  it('shows no picker for a product with no axes', () => {
    build(detail([]));
    // A free-size saree. The page must still be buyable.
    internals().detail.set(detail([variant('SAREE-FREE', {}, 6)]));

    expect(internals().axes()).toHaveLength(0);
    expect(internals().prompt()).toBe('Add to bag');
  });

  it('renders codes as copy, not as identifiers', () => {
    build(detail([]));
    expect(internals().label('color')).toBe('Colour');
    expect(internals().label('navy-blue')).toBe('Navy blue');
    expect(internals().label('bottom_wear')).toBe('Bottom wear');
  });
});

/**
 * Adding to the bag.
 *
 * <p>These exist because the button was inert: the handler was written, the
 * template never called it, and the page looked complete while nothing could be
 * bought from it. Nothing about that was visible in a screenshot, which is
 * exactly why it survived.
 */
describe('product detail — add to bag', () => {

  const variant = (sku: string, axes: Record<string, string>,
                   available: number): SellableVariant =>
    ({ id: sku, sku, axes, available, inStock: available > 0 });

  const view = (variants: SellableVariant[]): ProductDetail => ({
    product: { id: 'p1', code: 'KURTA-001', name: 'Chikankari kurta', status: 'ACTIVE', gender: null },
    copy: { name: 'Chikankari kurta', summary: null, description: null },
    breadcrumb: [],
    price: { from: 1299, to: 1299, highestMrp: 2199, currency: 'INR', varies: false },
    rating: { average: null, reviewCount: 0, distribution: {}, fitVerdict: null, fitResponses: 0 },
    variants, attributes: [], gallery: [], recommendations: [], selectedPrice: null,
  });

  // The page renders the header, which reads the same store for its bag count.
  const bag = () => ({
    add: vi.fn(async () => true),
    error: vi.fn(() => null as string | null),
    itemCount: () => 0,
    restore: vi.fn(async () => undefined),
  });

  const build = async (detail: ProductDetail, cart: ReturnType<typeof bag>) => {
    const api = {
      detail: async (_code: string, variantId?: string): Promise<ProductDetail> => ({
        ...detail,
        selectedPrice: variantId ? {
          variantId,
          listPrice: detail.price?.highestMrp ?? detail.price?.from ?? 0,
          sellingPrice: detail.price?.from ?? 0,
          currency: detail.price?.currency ?? 'INR',
          savingsAmount: 0,
          savingsPercentage: 0,
        } : null,
      }),
    };
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: ProductApi, useValue: api },
        { provide: CartStore, useValue: cart },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetailPageComponent);
    fixture.componentRef.setInput('code', 'KURTA-001');
    await fixture.whenStable();
    return fixture;
  };

  const internals = (fixture: { componentInstance: ProductDetailPageComponent }) =>
    fixture.componentInstance as unknown as {
      chosen: { set: (v: Record<string, string>) => void };
      addToBag: () => Promise<void>;
      addFailed: () => string | null;
      added: () => boolean;
      buttonLabel: () => string;
    };

  beforeEach(() => TestBed.resetTestingModule());

  /**
   * Clicked, not called. The bug these cover was a handler that existed and a
   * template that never invoked it, so a test calling `addToBag()` directly
   * would have passed against the broken page.
   */
  const clickAddToBag = async (fixture: { nativeElement: HTMLElement; whenStable: () => Promise<unknown> }) => {
    const button = fixture.nativeElement.querySelector<HTMLButtonElement>('.actions .primary');
    expect(button).not.toBeNull();
    button!.click();
    await fixture.whenStable();
    return button!;
  };

  it('adds the variant the customer chose, not the first one', async () => {
    const cart = bag();
    const fixture = await build(view([
      variant('K-NAVY-S', { color: 'navy-blue', size: 'S' }, 3),
      variant('K-NAVY-M', { color: 'navy-blue', size: 'M' }, 2),
    ]), cart);

    internals(fixture).chosen.set({ color: 'navy-blue', size: 'M' });
    await fixture.whenStable();
    await clickAddToBag(fixture);

    expect(cart.add).toHaveBeenCalledWith('K-NAVY-M', 1);
    expect(internals(fixture).added()).toBe(true);
  });

  it('refuses while an axis is still unchosen', async () => {
    const cart = bag();
    const fixture = await build(view([
      variant('K-NAVY-S', { color: 'navy-blue', size: 'S' }, 3),
      variant('K-NAVY-M', { color: 'navy-blue', size: 'M' }, 2),
    ]), cart);

    internals(fixture).chosen.set({ color: 'navy-blue' });
    await fixture.whenStable();
    const button = await clickAddToBag(fixture);

    // Half a selection resolves to no variant, and sending null would 400.
    expect(button.disabled).toBe(true);
    expect(cart.add).not.toHaveBeenCalled();
    expect(button.textContent?.trim()).toBe('Select size');
  });

  it('is buyable with no picker at all', async () => {
    const cart = bag();
    // A free-size saree: nothing to choose, so there is nothing to wait for.
    const fixture = await build(view([variant('SAREE-FREE', {}, 6)]), cart);

    const button = await clickAddToBag(fixture);
    expect(button.disabled).toBe(false);
    expect(cart.add).toHaveBeenCalledWith('SAREE-FREE', 1);
  });

  it('says why the bag refused rather than swallowing it', async () => {
    const cart = bag();
    cart.add.mockResolvedValue(false);
    cart.error.mockReturnValue('That size just sold out.');

    const fixture = await build(view([variant('SAREE-FREE', {}, 6)]), cart);
    await internals(fixture).addToBag();

    // The store's message, not a generic one: "sold out" and "no connection"
    // need different reactions from the customer.
    expect(internals(fixture).addFailed()).toBe('That size just sold out.');
    expect(internals(fixture).added()).toBe(false);
  });
});

/**
 * Variant photography.
 *
 * <p>The endpoint has always accepted a variant id and returned that
 * colourway's images; the page never sent one, so picking teal left the maroon
 * photograph on screen.
 */
describe('product detail — gallery follows the variant', () => {

  const media = (name: string): MediaView => ({
    mediaId: name, storageKey: name, url: `/media/${name}.svg`, format: 'zoom',
    width: 720, height: 960, usage: 'GALLERY', fallback: false,
    variantUrls: { original: `/media/${name}.svg` },
  });

  const variants: SellableVariant[] = [
    { id: 'v-teal', sku: 'K-TEAL', axes: { color: 'teal' }, available: 8, inStock: true },
    { id: 'v-maroon', sku: 'K-MAROON', axes: { color: 'maroon' }, available: 4, inStock: true },
  ];

  const view = (gallery: MediaView[]): ProductDetail => ({
    product: { id: 'p1', code: 'KURTI-001', name: 'Printed kurti', status: 'ACTIVE', gender: null },
    copy: { name: 'Printed kurti', summary: null, description: null },
    breadcrumb: [],
    price: { from: 799, to: 799, highestMrp: 1499, currency: 'INR', varies: false },
    rating: { average: null, reviewCount: 0, distribution: {}, fitVerdict: null, fitResponses: 0 },
    variants, attributes: [], gallery, recommendations: [], selectedPrice: null,
  });

  /** Records every call so the tests can assert what was actually requested. */
  const api = () => {
    const calls: (string | undefined)[] = [];
    return {
      calls,
      detail: vi.fn(async (_code: string, variantId?: string) => {
        calls.push(variantId);
        return view(variantId === 'v-teal' ? [media('teal-1'), media('teal-2')]
                  : variantId === 'v-maroon' ? [media('maroon-1')]
                  : [media('style-1')]);
      }),
    };
  };

  const build = async (products: ReturnType<typeof api>) => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: ProductApi, useValue: products },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetailPageComponent);
    fixture.componentRef.setInput('code', 'KURTI-001');
    await fixture.whenStable();
    return fixture;
  };

  const internals = (fixture: { componentInstance: ProductDetailPageComponent }) =>
    fixture.componentInstance as unknown as {
      chosen: { set: (v: Record<string, string>) => void };
      gallery: () => readonly MediaView[];
      activeImage: () => number;
      show: (i: number) => void;
      activeMedia: () => MediaView | null;
      loadGallery: (variantId: string | null) => Promise<void>;
      selectedPrice: () => { variantId: string } | null;
      priceState: () => string;
      canAddToBag: () => boolean;
      retryPrice: () => void;
    };

  beforeEach(() => TestBed.resetTestingModule());

  it('shows the style gallery before anything is chosen', async () => {
    const products = api();
    const fixture = await build(products);

    expect(internals(fixture).gallery().map(m => m.mediaId)).toEqual(['style-1']);
    expect(products.calls).toEqual([undefined]);
  });

  it('asks for the chosen colourway and shows its images', async () => {
    const products = api();
    const fixture = await build(products);

    internals(fixture).chosen.set({ color: 'teal' });
    await fixture.whenStable();

    expect(products.calls).toContain('v-teal');
    expect(internals(fixture).gallery().map(m => m.mediaId)).toEqual(['teal-1', 'teal-2']);
  });

  it('resets to the first image when the colourway changes', async () => {
    const products = api();
    const fixture = await build(products);

    internals(fixture).chosen.set({ color: 'teal' });
    await fixture.whenStable();
    internals(fixture).show(1);
    expect(internals(fixture).activeMedia()?.mediaId).toBe('teal-2');

    internals(fixture).chosen.set({ color: 'maroon' });
    await fixture.whenStable();

    // Maroon has one image; keeping index 1 would have shown an empty frame.
    expect(internals(fixture).activeImage()).toBe(0);
    expect(internals(fixture).activeMedia()?.mediaId).toBe('maroon-1');
  });

  it('does not re-fetch a colourway it has already loaded', async () => {
    const products = api();
    const fixture = await build(products);

    internals(fixture).chosen.set({ color: 'teal' });
    await fixture.whenStable();
    internals(fixture).chosen.set({ color: 'maroon' });
    await fixture.whenStable();
    internals(fixture).chosen.set({ color: 'teal' });
    await fixture.whenStable();

    expect(products.calls.filter(c => c === 'v-teal')).toHaveLength(1);
    expect(internals(fixture).gallery().map(m => m.mediaId)).toEqual(['teal-1', 'teal-2']);
  });

  it('ignores a slow price response after returning to a cached variant', async () => {
    const products = api();
    const fixture = await build(products);
    await internals(fixture).loadGallery('v-teal');
    let finish!: (value: ProductDetail) => void;
    products.detail.mockImplementationOnce(() => new Promise(resolve => { finish = resolve; }));
    const pending = internals(fixture).loadGallery('v-maroon');
    await internals(fixture).loadGallery('v-teal');
    finish({ ...view([media('maroon-1')]), selectedPrice: {
      variantId: 'v-maroon', listPrice: 1499, sellingPrice: 999,
      currency: 'INR', savingsAmount: 500, savingsPercentage: 33.36,
    } });
    await pending;
    expect(internals(fixture).gallery().map(m => m.mediaId)).toEqual(['teal-1', 'teal-2']);
    expect(internals(fixture).selectedPrice()?.variantId).not.toBe('v-maroon');
  });
});

describe('product detail — a missing price is never silent', () => {

  const variants: SellableVariant[] = [
    { id: 'v-m', sku: 'K-M', axes: { size: 'M' }, available: 8, inStock: true },
  ];

  const view = (selectedPrice: ProductDetail['selectedPrice']): ProductDetail => ({
    product: { id: 'p1', code: 'KURTI-001', name: 'Printed kurti', status: 'ACTIVE', gender: null },
    copy: { name: 'Printed kurti', summary: null, description: null },
    breadcrumb: [],
    price: { from: 799, to: 799, highestMrp: 1499, currency: 'INR', varies: false },
    rating: { average: null, reviewCount: 0, distribution: {}, fitVerdict: null, fitResponses: 0 },
    variants, attributes: [], gallery: [], recommendations: [], selectedPrice,
  });

  const priced = {
    variantId: 'v-m', listPrice: 1499, sellingPrice: 799,
    currency: 'INR', savingsAmount: 700, savingsPercentage: 46.7,
  };

  const build = async (detail: ReturnType<typeof vi.fn>) => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: ProductApi, useValue: { detail } },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetailPageComponent);
    fixture.componentRef.setInput('code', 'KURTI-001');
    await fixture.whenStable();
    return fixture;
  };

  const internals = (fixture: { componentInstance: ProductDetailPageComponent }) =>
    fixture.componentInstance as unknown as {
      loadGallery: (variantId: string | null) => Promise<void>;
      priceState: () => string;
      canAddToBag: () => boolean;
      retryPrice: () => void;
      addToBag: () => Promise<void>;
    };

  beforeEach(() => TestBed.resetTestingModule());

  it('reports a failed price lookup rather than blanking the price', async () => {
    const detail = vi.fn(async (_code: string, variantId?: string) => {
      if (variantId) throw new Error('network');
      return view(null);
    });
    const fixture = await build(detail);
    await internals(fixture).loadGallery('v-m');

    expect(internals(fixture).priceState()).toBe('failed');
    expect(internals(fixture).canAddToBag()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('could not load the price');
  });

  it('recovers when the shopper retries', async () => {
    // Driven by a flag rather than a call counter: the page may fetch the
    // variant on its own before the test does, and a counter would then be
    // spent on a call the test never made.
    let mode: 'fail' | 'ok' = 'fail';
    const detail = vi.fn(async (_code: string, variantId?: string) => {
      if (!variantId) return view(null);
      if (mode === 'fail') throw new Error('network');
      return view(priced);
    });
    const fixture = await build(detail);
    await internals(fixture).loadGallery('v-m');
    expect(internals(fixture).priceState()).toBe('failed');

    // The failure must not have been cached, or the retry would serve it back.
    mode = 'ok';
    await internals(fixture).loadGallery('v-m');
    expect(internals(fixture).priceState()).toBe('ready');
    expect(internals(fixture).canAddToBag()).toBe(true);
  });

  it('distinguishes a SKU with no price here from a failure', async () => {
    const detail = vi.fn(async () => view(null));
    const fixture = await build(detail);
    await internals(fixture).loadGallery('v-m');

    expect(internals(fixture).priceState()).toBe('unpriced');
    expect(internals(fixture).canAddToBag()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('not on sale in your country');
  });

  it('refuses to add to the bag without an authoritative price', async () => {
    const cartAdd = vi.fn(async () => true);
    const detail = vi.fn(async (_code: string, variantId?: string) => {
      if (variantId) throw new Error('network');
      return view(null);
    });
    // The page renders the header, which reads the same store for its bag count.
    const cart = {
      add: cartAdd,
      error: vi.fn(() => null as string | null),
      itemCount: () => 0,
      restore: vi.fn(async () => undefined),
    };
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: ProductApi, useValue: { detail } },
        { provide: CartStore, useValue: cart },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetailPageComponent);
    fixture.componentRef.setInput('code', 'KURTI-001');
    await fixture.whenStable();
    await internals(fixture).loadGallery('v-m');

    await internals(fixture).addToBag();
    expect(cartAdd).not.toHaveBeenCalled();
  });
});


/**
 * Curated recommendations.
 *
 * <p>A merchandiser linking two products in the Backoffice was, until now,
 * writing a row nothing read: only COMPLETE_THE_LOOK was ever fetched, and it
 * rendered as a list of names with no picture and no price. A curated SIMILAR
 * link had no effect anywhere, which is indistinguishable from the feature not
 * existing.
 */
describe('product detail — curated recommendations', () => {

  const item = (code: string) => ({
    id: code, code, name: code, brandName: 'Aranya', imageUrl: '/i.jpg', swatches: [],
    priceFrom: 999, priceTo: 999, highestMrp: 1499, priceVaries: false,
    averageRating: null, reviewCount: 0,
  });

  const view = (recommendations: ProductDetail['recommendations']): ProductDetail => ({
    product: { id: 'p1', code: 'KURTA-001', name: 'Chikankari kurta', status: 'ACTIVE', gender: null },
    copy: { name: 'Chikankari kurta', summary: null, description: null },
    breadcrumb: [],
    price: { from: 1299, to: 1299, highestMrp: 2199, currency: 'INR', varies: false },
    rating: { average: null, reviewCount: 0, distribution: {}, fitVerdict: null, fitResponses: 0 },
    variants: [], attributes: [], gallery: [], recommendations, selectedPrice: null,
  });

  const build = async (detail: ProductDetail) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: ProductApi, useValue: { detail: async () => detail } },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetailPageComponent);
    fixture.componentRef.setInput('code', 'KURTA-001');
    fixture.detectChanges();
    // The component loads its own detail; poking the signal first is undone the
    // moment that resolves, so let the real path populate it.
    await new Promise(resolve => setTimeout(resolve, 0));
    fixture.detectChanges();
    return fixture.componentInstance as unknown as {
      curatedRails: () => readonly { type: string; title: string; products: readonly unknown[] }[];
      showDerivedSimilar: () => boolean;
    };
  };

  it('turns each curated rail into real tiles, not bare links', async () => {
    const c = await build(view([{ type: 'COMPLETE_THE_LOOK', products: [item('BAG-JUTE-004')] }]));
    const rail = c.curatedRails()[0];

    expect(rail.title).toBe('Complete the look');
    // A recommendation with no picture and no price is a link, which is exactly
    // what the old text list was.
    expect(rail.products[0]).toMatchObject({ code: 'BAG-JUTE-004', imageUrl: '/i.jpg' });
  });

  it('labels every reference type the schema allows', async () => {
    const c = await build(view([
      { type: 'COMPLETE_THE_LOOK', products: [item('a')] },
      { type: 'SIMILAR', products: [item('b')] },
      { type: 'ACCESSORY', products: [item('c')] },
      { type: 'CROSS_SELL', products: [item('d')] },
      { type: 'UP_SELL', products: [item('e')] },
    ]));

    expect(c.curatedRails().map(r => r.title)).toEqual([
      'Complete the look', 'Similar products', 'Accessories',
      'Often bought with', 'You might also like',
    ]);
  });

  it('still shows an unlabelled type rather than dropping what was curated', async () => {
    const c = await build(view([{ type: 'FUTURE_TYPE', products: [item('a')] }]));

    expect(c.curatedRails()[0].title).toBe('future type');
  });

  it('stands the derived rail down when SIMILAR was curated', async () => {
    // Two rails headed "Similar products" is worse than one, and the curated
    // one was chosen deliberately.
    expect((await build(view([{ type: 'SIMILAR', products: [item('a')] }]))).showDerivedSimilar())
      .toBe(false);
  });

  it('keeps the derived rail when nothing similar was curated', async () => {
    expect((await build(view([{ type: 'ACCESSORY', products: [item('a')] }]))).showDerivedSimilar())
      .toBe(true);
    expect((await build(view([]))).showDerivedSimilar()).toBe(true);
  });
});
