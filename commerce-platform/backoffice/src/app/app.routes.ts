import { Routes } from '@angular/router';
import { StaffLoginPageComponent } from './auth/login.page';
import { BackofficeShellComponent } from './shell/shell.component';
import { staffAuthGuard } from './auth/staff-auth.guard';
import { OrdersAdminPageComponent } from './orders/orders.page';
import { OrderDetailPageComponent } from './orders/order-detail.page';
import { CustomersAdminPageComponent } from './customers/customers.page';
import { CustomerDetailPageComponent } from './customers/customer-detail.page';
import { CartsAdminPageComponent } from './carts/carts.page';
import { ReturnsAdminListPageComponent } from './returns/returns-list.page';
import { ReturnDetailPageComponent } from './returns/return-detail.page';
import { ReviewsAdminPageComponent } from './reviews/reviews.page';
import { CatalogAdminPageComponent } from './catalog/catalog.page';
import { ProductsAdminPageComponent } from './products/products.page';
import { ProductEditPageComponent } from './products/product-edit.page';
import { CategoriesAdminPageComponent } from './categories/categories.page';
import { CategoryEditPageComponent } from './categories/category-edit.page';
import { StoresAdminPageComponent } from './stores/stores.page';
import { StoreEditPageComponent } from './stores/store-edit.page';
import { WebsiteDetailsPageComponent } from './stores/website-details.page';
import { PublicationsAdminPageComponent } from './publications/publications.page';
import { WarehousesAdminPageComponent } from './warehouses/warehouses.page';
import { WarehouseEditPageComponent } from './warehouses/warehouse-edit.page';
import { TaxAdminPageComponent } from './tax/tax.page';
import { PricesAdminPageComponent } from './prices/prices.page';
import { StockAdminPageComponent } from './stock/stock.page';
import { SearchIndexAdminPageComponent } from './search/search-index.page';
import { OperatorsAdminPageComponent } from './operators/operators.page';
import { PromotionsAdminPageComponent } from './promotions/promotions.page';
import { PromotionEditPageComponent } from './promotions/promotion-edit.page';
import { CouponsAdminPageComponent } from './coupons/coupons.page';
import { CouponEditPageComponent } from './coupons/coupon-edit.page';
import { AuditAdminPageComponent } from './audit/audit.page';
import { DashboardAdminPageComponent } from './dashboard/dashboard.page';
import { ReportsAdminPageComponent } from './reports/reports.page';
import { MediaLibraryPageComponent } from './media/media-library.page';
import { MediaDetailsPageComponent } from './media/media-details.page';
import { MediaSettingsPageComponent } from './media/media-settings.page';
import { MediaConfigurationAuditPageComponent } from './media/media-configuration-audit.page';

/**
 * The whole app is the back office now — this used to be a route tree mounted
 * under `/backoffice` inside the storefront; extracting it into its own
 * Angular workspace is what makes it a genuinely separate application rather
 * than a lazy-loaded corner of the customer-facing one.
 */
export const routes: Routes = [
  { path: 'login', component: StaffLoginPageComponent },
  {
    path: '',
    component: BackofficeShellComponent,
    canActivate: [staffAuthGuard],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', component: DashboardAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Dashboard' } },
      { path: 'orders', component: OrdersAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Orders', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'orders/:orderNumber', component: OrderDetailPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Order detail', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'customers', component: CustomersAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Customers', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'customers/:id', component: CustomerDetailPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Customer detail', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'carts', component: CartsAdminPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Abandoned carts', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] } },
      { path: 'returns', component: ReturnsAdminListPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Returns', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] } },
      { path: 'returns/:code', component: ReturnDetailPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Return detail', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] } },
      { path: 'reviews', component: ReviewsAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Reviews', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] } },
      { path: 'products', component: ProductsAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Products', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'products/new', component: ProductEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'New product', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'products/:code', component: ProductEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Edit product', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'categories', component: CategoriesAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Categories', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'categories/new', component: CategoryEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'New category', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'categories/:code', component: CategoryEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Edit category', roles: ['ADMIN', 'MERCHANDISER'] } },
      // /media/configuration** must come before /media/:id — otherwise the
      // param route would swallow it.
      { path: 'media/configuration', component: MediaSettingsPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Media Settings', roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER'] } },
      { path: 'media/configuration/audit', component: MediaConfigurationAuditPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Media Configuration Audit', roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER'] } },
      { path: 'media', component: MediaLibraryPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Media Library',
                roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'] } },
      { path: 'media/:id', component: MediaDetailsPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Media Details',
                roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'] } },
      { path: 'stores', component: StoresAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Stores', roles: ['ADMIN'] } },
      { path: 'stores/new', component: StoreEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'New store', roles: ['ADMIN'] } },
      { path: 'stores/:code', component: StoreEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Edit store', roles: ['ADMIN'] } },
      // Flat, like the backend's own /admin/v1/websites/{id} — a website is
      // addressed by its own id everywhere else it's referenced, not nested
      // under its store's code the way the inline Websites tab list is.
      { path: 'websites/:websiteId', component: WebsiteDetailsPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Website details', roles: ['ADMIN'] } },
      { path: 'publications', component: PublicationsAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Publications', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'catalog', component: CatalogAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Catalog tools', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'prices', component: PricesAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Prices', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'stock', component: StockAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Stock', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'warehouses', component: WarehousesAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Warehouses', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'warehouses/new', component: WarehouseEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'New warehouse', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'warehouses/:code', component: WarehouseEditPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Edit warehouse', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'tax', component: TaxAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Tax', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'search', component: SearchIndexAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Search index', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'operators', component: OperatorsAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Operators', roles: ['ADMIN'] } },
      { path: 'promotions', component: PromotionsAdminPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Promotions', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'promotions/new', component: PromotionEditPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'New promotion', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'promotions/:code', component: PromotionEditPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Edit promotion', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'coupons', component: CouponsAdminPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Coupons', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'coupons/new', component: CouponEditPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'New coupon', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'coupons/:code', component: CouponEditPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Edit coupon', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'audit', component: AuditAdminPageComponent,
        canActivate: [staffAuthGuard], data: { title: 'Audit trail', roles: ['ADMIN'] } },
      { path: 'reports', component: ReportsAdminPageComponent,
        canActivate: [staffAuthGuard],
        data: { title: 'Reports', roles: ['ADMIN', 'MERCHANDISER', 'FINANCE_MANAGER', 'REPORT_VIEWER'] } },
    ],
  },
];
