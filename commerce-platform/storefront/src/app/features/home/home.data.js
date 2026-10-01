import { Injectable, inject, signal } from '@angular/core';
import { placeholderImage } from '../../core/placeholder-image';
import { ProductApi } from '../product/product.api';
import * as i0 from "@angular/core";
/**
 * Home page content.
 *
 * <p><b>Currently static, and the reason is a real gap rather than laziness.</b>
 * Two things are missing on the backend:
 *
 * <ul>
 *   <li><b>CMS</b> — hero slides and editorial rails are Wave 4. The
 *       `cms_component` model is designed but not built, so there is nothing to
 *       fetch.</li>
 *   <li><b>A listing endpoint</b> — `ProductSummary` returns id, code, status
 *       and gender. A tile needs a name, an image and a price range, so rendering
 *       a grid today would mean one product-detail call per tile. That is the
 *       first thing to add before this page can be wired up.</li>
 * </ul>
 *
 * <p>Everything is behind signals with the real shapes, so replacing this with
 * HTTP calls touches this file and nothing else.
 */
export class HomeDataService {
    productApi = inject(ProductApi);
    // Swapped for CDN renditions when the media pipeline lands; `product_media`
    // and `media_rendition` already exist for it.
    img(seed, w = 720, h = 960) {
        return placeholderImage(seed, w, h);
    }
    // Real campaign photography, cropped from the SHOOT-004/CHARAKHA drops —
    // see the DAM triage artifact for provenance. Everything else on this page
    // is still a placeholder pending the CMS and listing endpoint noted above;
    // these three are real because the photography existed to make them real.
    hero = signal([
        {
            headline: 'Woven for the Season',
            subhead: 'Banarasi silk, chikankari and gota — the Svarnim festive collection',
            ctaLabel: 'Shop festive',
            ctaHref: '/in/c/festive',
            imageUrl: '/media/home/hero-festive.jpg',
            align: 'right',
        },
        {
            headline: 'Everyday, Handmade',
            subhead: 'Breathable cotton and linen for the way you actually dress',
            ctaLabel: 'Shop everyday',
            ctaHref: '/in/c/everyday',
            imageUrl: '/media/home/hero-everyday.jpg',
            align: 'left',
        },
        {
            headline: 'The Handloom Room',
            subhead: 'Khadi, ikat and block print, sourced direct from weaving clusters',
            ctaLabel: 'Explore handloom',
            ctaHref: '/in/c/handloom',
            imageUrl: '/media/home/hero-handloom.jpg',
            align: 'right',
        },
    ], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "hero" }] : /* istanbul ignore next */ []));
    // 'sarees' and 'menswear' use real product photography since both
    // categories are stocked with photographed SKUs. Lehengas and Dresses have
    // no photographed product of their own — no lehenga or dress exists in the
    // DAM drops at all — so they borrow a saree shot on the reasoning that both
    // are women's festive wear; that's a deliberate stand-in, not a claim that
    // this is what a lehenga looks like, and should be replaced the moment real
    // photography exists for either category. 'kurtas' stays a placeholder:
    // every kurta actually photographed is menswear, and putting a man's photo
    // on the women's-kurta tile would be a wrong answer, not an approximate one.
    categories = signal([
        { code: 'sarees', name: 'Sarees', imageUrl: '/media/catalog/saree-matka-045-gold-grid.jpg' },
        { code: 'kurtas', name: 'Kurtas', imageUrl: this.img('kurtas', 400, 500) },
        { code: 'lehengas', name: 'Lehengas', imageUrl: '/media/catalog/saree-champ-127-champagne-grid.jpg' },
        { code: 'menswear', name: 'Men’s ethnic', imageUrl: '/media/catalog/men-kurta-058-coral-grid.jpg' },
        { code: 'dresses', name: 'Dresses', imageUrl: '/media/catalog/saree-fuchsia-118-magenta-grid.jpg' },
        { code: 'jewellery', name: 'Jewellery', imageUrl: '/media/home/jewellery-tile.jpg' },
    ], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "categories" }] : /* istanbul ignore next */ []));
    // Both rails were previously seeded with two SKUs (DUP-CHAN-012,
    // JUTTI-MIR-009) that do not exist in the catalogue at all — a fictional
    // dupatta and jutti with no product behind the tile. Replaced with real,
    // purchasable SKUs that have real photography, pulled from the products
    // added this session (code, price, rating and image all match the database).
    railTemplates = [
        {
            title: 'New this week',
            subtitle: 'Fresh arrivals, restocked every Thursday',
            viewAllHref: '/in/c/new-in',
            products: [
                this.tile('SAREE-MATKA-045', 'Matka silk saree', 'Meher', 'catalog/saree-matka-045-gold-grid.jpg', 3499, 3499, 5999, ['#c9a227'], 'New', 5.0, 1),
                this.tile('MEN-KURTA-058', 'Coral cotton kurta', 'Rivaaz', 'catalog/men-kurta-058-coral-grid.jpg', 1499, 1499, 2399, ['#ff7f50'], 'New', 5.0, 1),
                this.tile('SAREE-CHAMP-127', 'Champagne silk saree', 'Meher', 'catalog/saree-champ-127-champagne-grid.jpg', 3799, 3799, 6499, ['#e8d9b5'], 'New', 5.0, 1),
                this.tile('SAREE-ROYAL-135', 'Royal blue saree with red trim', 'Meher', 'catalog/saree-royal-135-royal-blue-grid.jpg', 3499, 3499, 5999, ['#3b4d8f'], 'New', 5.0, 1),
                this.tile('MEN-KURTA-066', 'Navy blue kurta', 'Rivaaz', 'catalog/men-kurta-066-navy-blue-grid.jpg', 1599, 1599, 2599, ['#1e3a5f'], null, 5.0, 1),
            ],
        },
        {
            title: 'Under ₹1,499',
            subtitle: 'Everyday ethnic that does not feel everyday',
            viewAllHref: '/in/c/under-1499',
            products: [
                this.tile('MEN-KURTA-074', 'Ivory cotton kurta', 'Rivaaz', 'catalog/men-kurta-074-ivory-grid.jpg', 1399, 1399, 2199, ['#f7f3e8'], null, 4.0, 1),
                this.tile('MEN-KURTA-099', 'Sky blue kurta', 'Rivaaz', 'catalog/men-kurta-099-sky-blue-grid.jpg', 1399, 1399, 2199, ['#87ceeb'], null, 5.0, 1),
                this.tile('MEN-KURTA-082', 'Rust brown kurta', 'Rivaaz', 'catalog/men-kurta-082-rust-grid.jpg', 1499, 1499, 2399, ['#b7410e'], null, 5.0, 1),
            ],
        },
    ];
    /**
     * Empty until the pricing domain answers. Rendering no rail for a moment is
     * preferable to presenting an INR amount as if it were AUD, USD or GBP.
     */
    rails = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "rails" }] : /* istanbul ignore next */ []));
    constructor() {
        void this.loadPrices();
    }
    async loadPrices() {
        const codes = this.railTemplates.flatMap(rail => rail.products.map(product => product.code));
        try {
            const prices = await this.productApi.priceRanges(codes);
            this.rails.set(this.railTemplates.map(rail => ({
                ...rail,
                // An absent range means the product is not commercially priced in this
                // market. It must disappear rather than retain its template INR amount.
                products: rail.products
                    .filter(product => prices[product.code] != null)
                    .map(product => ({ ...product, price: prices[product.code] })),
            })));
        }
        catch {
            // The rest of the home page remains useful. A failed pricing call must
            // never fall back to made-up or relabelled amounts.
            this.rails.set([]);
        }
    }
    tile(code, name, brand, imagePath, from, to, mrp, swatches, badge, rating, reviewCount) {
        return {
            code, name, brand,
            imageUrl: `/media/${imagePath}`,
            price: { from, to, highestMrp: mrp, currency: 'INR', varies: from !== to },
            swatches, badge, rating, reviewCount,
        };
    }
    static ɵfac = function HomeDataService_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || HomeDataService)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: HomeDataService, factory: HomeDataService.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(HomeDataService, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], () => [], null); })();
