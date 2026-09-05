import { Routes } from '@angular/router';
import { StaffLoginPageComponent } from './auth/login.page';
import { BackofficeShellComponent } from './shell/shell.component';
import { staffAuthGuard } from './auth/staff-auth.guard';
import { OrdersAdminPageComponent } from './orders/orders.page';
import { ReturnsAdminListPageComponent } from './returns/returns-list.page';
import { ReturnDetailPageComponent } from './returns/return-detail.page';
import { ReviewsAdminPageComponent } from './reviews/reviews.page';
import { CatalogAdminPageComponent } from './catalog/catalog.page';
import { PricesAdminPageComponent } from './prices/prices.page';
import { StockAdminPageComponent } from './stock/stock.page';
import { SearchIndexAdminPageComponent } from './search/search-index.page';
import { OperatorsAdminPageComponent } from './operators/operators.page';

/**
 * The back office, outside the shopper's `:market/...` tree entirely — an
 * operator is not browsing a storefront, and nothing here should share a
 * layout, a cart, or an auth token with someone who is.
 */
export const backofficeRoutes: Routes = [
  { path: 'login', component: StaffLoginPageComponent },
  {
    path: '',
    component: BackofficeShellComponent,
    canActivate: [staffAuthGuard],
    children: [
      { path: '', redirectTo: 'orders', pathMatch: 'full' },
      { path: 'orders', component: OrdersAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'returns', component: ReturnsAdminListPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] } },
      { path: 'returns/:code', component: ReturnDetailPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] } },
      { path: 'reviews', component: ReviewsAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] } },
      { path: 'catalog', component: CatalogAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'prices', component: PricesAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'stock', component: StockAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'search', component: SearchIndexAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'operators', component: OperatorsAdminPageComponent,
        canActivate: [staffAuthGuard], data: { roles: ['ADMIN'] } },
    ],
  },
];
