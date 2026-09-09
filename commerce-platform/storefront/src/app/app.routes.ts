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
 * Market-prefixed routes: /in, /in/c/kurtas, /ae, /ae/c/sarees.
 *
 * <p>The market is a path segment rather than a cookie so each one is
 * separately crawlable, shareable and cacheable. `withComponentInputBinding`
 * feeds :code straight into the page's `input()`.
 */
export const routes: Routes = [
  // The back office is a separate Angular application (commerce-platform/backoffice), not
  // a route here — an operator is not shopping a store, and this app should
  // not build, deploy, or auth like one just because it once shared a bundle.
  { path: '', component: HomePageComponent },
  { path: ':market/c/:code', component: CategoryPageComponent },
  { path: ':market/stores', component: StoreLocatorPageComponent },
  { path: ':market/wishlist', component: WishlistPageComponent },
  { path: ':market/sign-in', component: SignInPageComponent },
  { path: ':market/sign-up', component: SignUpPageComponent },
  { path: ':market/p/:code', component: ProductDetailPageComponent },
  { path: ':market/search', component: SearchPageComponent },
  { path: ':market/cart', component: CartPageComponent },
  { path: ':market/checkout', component: CheckoutPageComponent },
  { path: ':market/account', component: AccountPageComponent,
    canActivate: [signedInGuard] },
  { path: ':market/orders/:orderNumber', component: OrderDetailPageComponent,
    canActivate: [signedInGuard] },
  { path: ':market', component: HomePageComponent },
];
