import { Routes } from '@angular/router';
import { HomePageComponent } from './features/home/home.page';
import { CategoryPageComponent } from './features/category/category.page';
import { WishlistPageComponent } from './features/wishlist/wishlist.page';
import { SignInPageComponent } from './features/user/sign-in.page';
import { AccountPageComponent } from './features/user/account.page';
import { signedInGuard } from './features/user/auth.guard';
import { SignUpPageComponent } from './features/user/sign-up.page';
import { ProductDetailPageComponent } from './features/product/product-detail.page';
import { SearchPageComponent } from './features/search/search.page';
import { CartPageComponent } from './features/cart/cart.page';
import { CheckoutPageComponent } from './features/checkout/checkout.page';
import { OrderDetailPageComponent } from './features/orders/order-detail.page';
import { StoreLocatorPageComponent } from './features/store-locator/store-locator.page';

/**
 * Canonical routes carry country and storefront:
 * /in/apparel and /us/apparel/c/sarees.
 *
 * <p>The country is explicit while the backend resolves the applicable market
 * for that country and storefront. `withComponentInputBinding` feeds :code
 * straight into the page's `input()`.
 */
const storefrontChildren: Routes = [
  // The back office is a separate Angular application (commerce-platform/backoffice), not
  // a route here — an operator is not shopping a store, and this app should
  // not build, deploy, or auth like one just because it once shared a bundle.
  { path: '', component: HomePageComponent },
  { path: 'c/:code', component: CategoryPageComponent },
  { path: 'stores', component: StoreLocatorPageComponent },
  { path: 'wishlist', component: WishlistPageComponent },
  { path: 'sign-in', component: SignInPageComponent },
  { path: 'sign-up', component: SignUpPageComponent },
  { path: 'p/:code', component: ProductDetailPageComponent },
  { path: 'search', component: SearchPageComponent },
  { path: 'cart', component: CartPageComponent },
  { path: 'checkout', component: CheckoutPageComponent },
  { path: 'account', component: AccountPageComponent,
    canActivate: [signedInGuard] },
  { path: 'orders/:orderNumber', component: OrderDetailPageComponent,
    canActivate: [signedInGuard] },
];

export const routes: Routes = [
  // Compatibility for old bookmarks. Bootstrap replaces these with the canonical
  // URL after the server has resolved the default country and market. It comes
  // first so an old two-letter storefront such as /in/c/kurtas is not mistaken
  // for country=in, storefront=c; the router backtracks to the
  // canonical route when the remaining path is not a storefront child.
  { path: ':storefront', children: storefrontChildren },
  { path: ':country/:storefront', children: storefrontChildren },
  { path: '', component: HomePageComponent },
];
