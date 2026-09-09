import { RenderMode, ServerRoute } from '@angular/ssr';
import { MARKETS } from './core/store-context';

/**
 * Server rendering strategy.
 *
 * <p>The market set is small, known and changes rarely, so every market's home
 * page is prerendered at build time rather than rendered per request. That gives
 * the fastest possible first paint on the page most organic traffic lands on —
 * which matters more here than anywhere else, because this storefront is browsed
 * on mid-range Android over patchy mobile data.
 *
 * <p>Product and category pages will be `RenderMode.Server` instead: their
 * content changes with price and stock, and prerendering would serve a figure
 * the customer cannot be charged.
 */
export const serverRoutes: ServerRoute[] = [
  // Operator-only and behind its own auth; nothing here should ever be
  // server-rendered or crawled.
  { path: 'backoffice/**', renderMode: RenderMode.Client },
  {
    path: ':market',
    renderMode: RenderMode.Prerender,
    getPrerenderParams: async () => MARKETS.map(market => ({ market: market.urlPrefix })),
  },
  // Category pages are rendered per request, not prerendered: their contents
  // change with price, stock and publication, and a prerendered grid would show
  // figures the customer cannot be charged.
  { path: ':market/c/:code', renderMode: RenderMode.Server },
  // A store's location list changes whenever an operator edits it in the
  // Backoffice, and this page has no per-market parameter set the way the
  // home page does — rendering per request keeps it current without a
  // rebuild, the same reasoning as category/product/search below.
  { path: ':market/stores', renderMode: RenderMode.Server },
  // Per-customer and behind a token: nothing to prerender, and nothing a
  // crawler should ever see.
  { path: ':market/wishlist', renderMode: RenderMode.Client },
  // A credential form has nothing to prerender and must never be cached.
  { path: ':market/sign-in', renderMode: RenderMode.Client },
  { path: ':market/sign-up', renderMode: RenderMode.Client },
  // Per-browser and changing on every interaction; nothing to prerender.
  { path: ':market/cart', renderMode: RenderMode.Client },
  { path: ':market/checkout', renderMode: RenderMode.Client },
  // The product page is where organic search lands, so it renders on the server
  // — but per request, because price and stock must never be served from a cache.
  { path: ':market/p/:code', renderMode: RenderMode.Server },
  // Rendered per request, like a category page and for the same reasons: the
  // results carry live price and stock, and this is a landing page for anyone
  // following a shared link, so it has to arrive with results rather than a
  // spinner.
  { path: ':market/search', renderMode: RenderMode.Server },
  { path: ':market/account', renderMode: RenderMode.Client },
  { path: ':market/orders/:orderNumber', renderMode: RenderMode.Client },
  { path: '**', renderMode: RenderMode.Prerender },
];
