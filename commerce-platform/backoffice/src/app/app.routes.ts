import { Routes } from '@angular/router';
import { staffAuthGuard } from './auth/staff-auth.guard';

/**
 * The whole app is the back office now — this used to be a route tree mounted
 * under `/backoffice` inside the storefront; extracting it into its own
 * Angular workspace is what makes it a genuinely separate application rather
 * than a lazy-loaded corner of the customer-facing one.
 *
 * <p>Every screen is nonetheless loaded on demand, which is a different thing
 * from where the application lives: eagerly importing all 47 of them put 935 kB
 * in the initial bundle, against a 1 MB build-failure budget, so each new screen
 * was spending headroom the next one needed. Split, the entry bundle is 300 kB
 * and a screen costs only its own chunk.
 *
 * <p>The guard stays a normal import. It runs before any of these resolve, and
 * deferring the thing that decides whether to load a route would mean fetching
 * a chunk to find out the operator may not see it.
 */
export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./auth/login.page').then(m => m.StaffLoginPageComponent) },
  // Where an identity provider's sign-in lands the browser; outside the guard, like login.
  { path: 'sso/complete', loadComponent: () => import('./auth/sso-complete.page').then(m => m.SsoCompletePageComponent) },
  {
    path: '',
    loadComponent: () => import('./shell/shell.component').then(m => m.BackofficeShellComponent),
    canActivate: [staffAuthGuard],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', loadComponent: () => import('./dashboard/dashboard.page').then(m => m.DashboardAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Dashboard' } },
      { path: 'orders', loadComponent: () => import('./orders/orders.page').then(m => m.OrdersAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Orders', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'orders/:orderNumber', loadComponent: () => import('./orders/order-detail.page').then(m => m.OrderDetailPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Order detail', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'customers', loadComponent: () => import('./customers/customers.page').then(m => m.CustomersAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Customers', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'customers/:id', loadComponent: () => import('./customers/customer-detail.page').then(m => m.CustomerDetailPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Customer detail', roles: ['ADMIN', 'CUSTOMER_SERVICE'] } },
      { path: 'carts', loadComponent: () => import('./carts/carts.page').then(m => m.CartsAdminPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Abandoned carts', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] } },
      { path: 'returns', loadComponent: () => import('./returns/returns-list.page').then(m => m.ReturnsAdminListPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Returns', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] } },
      { path: 'returns/:code', loadComponent: () => import('./returns/return-detail.page').then(m => m.ReturnDetailPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Return detail', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] } },
      { path: 'reviews', loadComponent: () => import('./reviews/reviews.page').then(m => m.ReviewsAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Reviews', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] } },
      { path: 'products', loadComponent: () => import('./products/products.page').then(m => m.ProductsAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Products', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'products/new', loadComponent: () => import('./products/product-edit.page').then(m => m.ProductEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'New product', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'products/:code', loadComponent: () => import('./products/product-edit.page').then(m => m.ProductEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Edit product', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'categories', loadComponent: () => import('./categories/categories.page').then(m => m.CategoriesAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Categories', roles: ['ADMIN', 'MERCHANDISER'] } },
      // Both must come before /categories/:code — the param route would
      // otherwise swallow them and look up a category called "order".
      { path: 'categories/order', loadComponent: () => import('./categories/department-order.page').then(m => m.DepartmentOrderPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Menu order', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'categories/new', loadComponent: () => import('./categories/category-edit.page').then(m => m.CategoryEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'New category', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'categories/:code', loadComponent: () => import('./categories/category-edit.page').then(m => m.CategoryEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Edit category', roles: ['ADMIN', 'MERCHANDISER'] } },
      // /media/configuration** must come before /media/:id — otherwise the
      // param route would swallow it.
      { path: 'media/configuration', loadComponent: () => import('./media/media-settings.page').then(m => m.MediaSettingsPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Media Settings', roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER'] } },
      { path: 'media/configuration/audit', loadComponent: () => import('./media/media-configuration-audit.page').then(m => m.MediaConfigurationAuditPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Media Configuration Audit', roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER'] } },
      { path: 'media', loadComponent: () => import('./media/media-library.page').then(m => m.MediaLibraryPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Media Library',
                roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'] } },
      { path: 'media/:id', loadComponent: () => import('./media/media-details.page').then(m => m.MediaDetailsPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Media Details',
                roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'] } },
      { path: 'cms/pages', loadComponent: () => import('./cms/cms-pages.page').then(m => m.CmsPagesComponent), canActivate: [staffAuthGuard], data: { title: 'Content Pages', roles: ['ADMIN', 'SUPER_ADMIN', 'CONTENT_MANAGER'] } },
      { path: 'cms/pages/new', loadComponent: () => import('./cms/cms-page-edit.page').then(m => m.CmsPageEditComponent), canActivate: [staffAuthGuard], data: { title: 'New Content Page', roles: ['ADMIN', 'SUPER_ADMIN', 'CONTENT_MANAGER'] } },
      { path: 'cms/pages/:code', loadComponent: () => import('./cms/cms-page-edit.page').then(m => m.CmsPageEditComponent), canActivate: [staffAuthGuard], data: { title: 'Edit Content Page', roles: ['ADMIN', 'SUPER_ADMIN', 'CONTENT_MANAGER'] } },
      { path: 'stores', loadComponent: () => import('./stores/stores.page').then(m => m.StoresAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Stores', roles: ['ADMIN'] } },
      { path: 'stores/new', loadComponent: () => import('./stores/store-edit.page').then(m => m.StoreEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'New store', roles: ['ADMIN'] } },
      { path: 'stores/:code', loadComponent: () => import('./stores/store-edit.page').then(m => m.StoreEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Edit store', roles: ['ADMIN'] } },
      // Flat, like the backend's own /admin/v1/websites/{id} — a website is
      // addressed by its own id everywhere else it's referenced, not nested
      // under its store's code the way the inline Websites tab list is.
      // Markets sit beside stores rather than under one: a market is shared
      // geography, and nesting it inside a store would suggest it belongs to it.
      { path: 'markets', loadComponent: () => import('./markets/markets.page').then(m => m.MarketsPageComponent), data: { roles: ['ADMIN'] } },
      { path: 'content/menus', loadComponent: () => import('./content/menus.page').then(m => m.MenusPageComponent),
        data: { roles: ['ADMIN', 'CONTENT_MANAGER', 'MERCHANDISER'] } },
      { path: 'content/templates', loadComponent: () => import('./content/templates.page').then(m => m.TemplatesPageComponent),
        data: { roles: ['ADMIN', 'CONTENT_MANAGER'] } },
      { path: 'content/segments', loadComponent: () => import('./content/segments.page').then(m => m.SegmentsPageComponent),
        data: { roles: ['ADMIN', 'CONTENT_MANAGER', 'MARKETING_MANAGER'] } },
      { path: 'markets/new', loadComponent: () => import('./markets/market-edit.page').then(m => m.MarketEditPageComponent), data: { roles: ['ADMIN'] } },
      { path: 'markets/:marketId', loadComponent: () => import('./markets/market-edit.page').then(m => m.MarketEditPageComponent), data: { roles: ['ADMIN'] } },
      { path: 'websites/:websiteId', loadComponent: () => import('./stores/website-details.page').then(m => m.WebsiteDetailsPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Website details', roles: ['ADMIN'] } },
      { path: 'catalogs', loadComponent: () => import('./catalog/catalogs.page').then(m => m.CatalogsAdminPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Catalogs', roles: ['ADMIN', 'MERCHANDISER', 'CATALOG_MANAGER'] } },
      // "Catalog tools" is gone: attributes, categories, cross-references and
      // media are tabs on the product itself now, where the product does not
      // have to be found by typing its code. Redirected rather than deleted,
      // because the URL was in the nav for long enough to be bookmarked, and an
      // unmatched route here renders a blank shell rather than saying anything.
      { path: 'catalog', redirectTo: 'products', pathMatch: 'full' },
      { path: 'publications', loadComponent: () => import('./publications/publications.page').then(m => m.PublicationsAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Publications', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'prices', loadComponent: () => import('./prices/prices.page').then(m => m.PricesAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Prices', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'price-rules', loadComponent: () => import('./prices/price-rules.page').then(m => m.PriceRulesPageComponent),
        data: { roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'price-overrides', loadComponent: () => import('./prices/price-overrides.page').then(m => m.PriceOverridesPageComponent),
        data: { roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'stock', loadComponent: () => import('./stock/stock.page').then(m => m.StockAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Stock', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'warehouses', loadComponent: () => import('./warehouses/warehouses.page').then(m => m.WarehousesAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Warehouses', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'warehouses/new', loadComponent: () => import('./warehouses/warehouse-edit.page').then(m => m.WarehouseEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'New warehouse', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'warehouses/:code', loadComponent: () => import('./warehouses/warehouse-edit.page').then(m => m.WarehouseEditPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Edit warehouse', roles: ['ADMIN', 'INVENTORY'] } },
      { path: 'tax', loadComponent: () => import('./tax/tax.page').then(m => m.TaxAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Tax', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'search', loadComponent: () => import('./search/search-index.page').then(m => m.SearchIndexAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Search index', roles: ['ADMIN', 'MERCHANDISER'] } },
      { path: 'operators', loadComponent: () => import('./operators/operators.page').then(m => m.OperatorsAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Operators', roles: ['ADMIN'] } },
      { path: 'promotions', loadComponent: () => import('./promotions/promotions.page').then(m => m.PromotionsAdminPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Promotions', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'promotions/new', loadComponent: () => import('./promotions/promotion-edit.page').then(m => m.PromotionEditPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'New promotion', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'promotions/:code', loadComponent: () => import('./promotions/promotion-edit.page').then(m => m.PromotionEditPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Edit promotion', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'coupons', loadComponent: () => import('./coupons/coupons.page').then(m => m.CouponsAdminPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Coupons', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'coupons/new', loadComponent: () => import('./coupons/coupon-edit.page').then(m => m.CouponEditPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'New coupon', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'coupons/:code', loadComponent: () => import('./coupons/coupon-edit.page').then(m => m.CouponEditPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Edit coupon', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] } },
      { path: 'audit', loadComponent: () => import('./audit/audit.page').then(m => m.AuditAdminPageComponent),
        canActivate: [staffAuthGuard], data: { title: 'Audit trail', roles: ['ADMIN'] } },
      { path: 'reports', loadComponent: () => import('./reports/reports.page').then(m => m.ReportsAdminPageComponent),
        canActivate: [staffAuthGuard],
        data: { title: 'Reports', roles: ['ADMIN', 'MERCHANDISER', 'FINANCE_MANAGER', 'REPORT_VIEWER'] } },
    ],
  },
];
