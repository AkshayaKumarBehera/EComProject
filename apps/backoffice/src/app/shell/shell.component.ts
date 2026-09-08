import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { StaffAuthStore } from '../auth/staff-auth.store';
import { StaffRole } from '../auth/staff.models';
import { TopBarComponent } from '../shared/top-bar/top-bar';

interface NavItem {
  readonly path: string;
  readonly label: string;
  readonly roles: readonly StaffRole[];
}

/**
 * The back office's own chrome — a sidebar and a topbar, never the shop's
 * header and footer. An operator moving stock or approving a return is not
 * shopping, and showing them a cart icon invites clicking the wrong thing.
 */
@Component({
  selector: 'app-backoffice-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, RouterLinkActive, RouterOutlet, TopBarComponent],
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.scss',
})
export class BackofficeShellComponent {

  protected readonly auth = inject(StaffAuthStore);

  // Mirrors SecurityConfig's role rules exactly, so nobody sees a nav item
  // that leads to a page the backend will just refuse.
  protected readonly nav: readonly NavItem[] = [
    { path: 'dashboard', label: 'Dashboard', roles: [] },
    { path: 'orders', label: 'Orders', roles: ['ADMIN', 'CUSTOMER_SERVICE'] },
    { path: 'customers', label: 'Customers', roles: ['ADMIN', 'CUSTOMER_SERVICE'] },
    { path: 'carts', label: 'Abandoned carts', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] },
    { path: 'promotions', label: 'Promotions', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] },
    { path: 'coupons', label: 'Coupons', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] },
    { path: 'returns', label: 'Returns', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] },
    { path: 'reviews', label: 'Reviews', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] },
    { path: 'products', label: 'Products', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'categories', label: 'Categories', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'publications', label: 'Publications', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'catalog', label: 'Catalog tools', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'media', label: 'Media Library',
      roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'] },
    { path: 'media/configuration', label: 'Media Settings', roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER'] },
    { path: 'stores', label: 'Stores', roles: ['ADMIN'] },
    { path: 'prices', label: 'Prices', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'tax', label: 'Tax', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'stock', label: 'Stock', roles: ['ADMIN', 'INVENTORY'] },
    { path: 'warehouses', label: 'Warehouses', roles: ['ADMIN', 'INVENTORY'] },
    { path: 'search', label: 'Search index', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'operators', label: 'Operators', roles: ['ADMIN'] },
    { path: 'audit', label: 'Audit trail', roles: ['ADMIN'] },
    { path: 'reports', label: 'Reports', roles: ['ADMIN', 'MERCHANDISER', 'FINANCE_MANAGER', 'REPORT_VIEWER'] },
  ];

  protected visibleNav(): readonly NavItem[] {
    // An empty roles list means "any signed-in operator" — Dashboard's own
    // case — not "nobody"; `has()` with no arguments is vacuously false.
    return this.nav.filter(item => item.roles.length === 0 || this.auth.has(...item.roles));
  }
}
