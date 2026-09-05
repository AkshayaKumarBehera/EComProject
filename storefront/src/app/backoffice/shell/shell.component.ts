import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet, Router } from '@angular/router';
import { StaffAuthStore } from '../auth/staff-auth.store';
import { StaffRole } from '../auth/staff.models';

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
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.scss',
})
export class BackofficeShellComponent {

  protected readonly auth = inject(StaffAuthStore);
  private readonly router = inject(Router);

  // Mirrors SecurityConfig's role rules exactly, so nobody sees a nav item
  // that leads to a page the backend will just refuse.
  protected readonly nav: readonly NavItem[] = [
    { path: 'orders', label: 'Orders', roles: ['ADMIN', 'CUSTOMER_SERVICE'] },
    { path: 'returns', label: 'Returns', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] },
    { path: 'reviews', label: 'Reviews', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] },
    { path: 'catalog', label: 'Catalog', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'prices', label: 'Prices', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'stock', label: 'Stock', roles: ['ADMIN', 'INVENTORY'] },
    { path: 'search', label: 'Search index', roles: ['ADMIN', 'MERCHANDISER'] },
    { path: 'operators', label: 'Operators', roles: ['ADMIN'] },
  ];

  protected visibleNav(): readonly NavItem[] {
    return this.nav.filter(item => this.auth.has(...item.roles));
  }

  protected async signOut(): Promise<void> {
    await this.auth.signOut();
    void this.router.navigateByUrl('/backoffice/login');
  }
}
