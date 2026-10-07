import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { StaffAuthStore } from '../auth/staff-auth.store';
import { StaffRole } from '../auth/staff.models';
import { TopBarComponent } from '../shared/top-bar/top-bar';

/**
 * A leaf has its own route; a group has {@link children} instead and exists
 * only to gather related leaves under one expandable node — mirroring the
 * explorer tree in SAP Hybris's own Backoffice (a "Media" node containing
 * "Media Library"/"Media Settings", rather than both sitting flat in the
 * sidebar). A node's own `roles` gates a leaf directly; a group's visibility
 * is derived from which children survive that same filter, never checked on
 * the group itself — see {@link visibleNav}.
 *
 * <p>{@link comingSoon} is a third kind of leaf: no {@code path} because
 * there is genuinely nowhere to send anyone yet (no backend, no screen) —
 * shown, disabled, so the tree's shape communicates what's planned without
 * a dead link that 404s or silently does nothing when clicked.
 */
interface NavItem {
  readonly path?: string;
  readonly label: string;
  readonly roles: readonly StaffRole[];
  readonly children?: readonly NavItem[];
  readonly comingSoon?: boolean;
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
  private readonly router = inject(Router);

  // Mirrors SecurityConfig's role rules exactly, so nobody sees a nav item
  // that leads to a page the backend will just refuse.
  protected readonly nav: readonly NavItem[] = [
    { path: 'dashboard', label: 'Dashboard', roles: [] },
    {
      label: 'Sales',
      roles: ['ADMIN', 'CUSTOMER_SERVICE', 'MERCHANDISER', 'INVENTORY'],
      children: [
        { path: 'orders', label: 'Orders', roles: ['ADMIN', 'CUSTOMER_SERVICE'] },
        { path: 'carts', label: 'Carts', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] },
        { path: 'returns', label: 'Returns', roles: ['ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY'] },
      ],
    },
    {
      label: 'Customers',
      roles: ['ADMIN', 'CUSTOMER_SERVICE'],
      children: [
        { label: 'B2B Customer', roles: [], comingSoon: true },
        { path: 'customers', label: 'B2C Customer', roles: ['ADMIN', 'CUSTOMER_SERVICE'] },
        { path: 'operators', label: 'Employee', roles: ['ADMIN'] },
      ],
    },
    {
      label: 'Marketing',
      roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER', 'CUSTOMER_SERVICE'],
      children: [
        { path: 'reviews', label: 'Reviews', roles: ['ADMIN', 'MERCHANDISER', 'CUSTOMER_SERVICE'] },
        { label: 'Voucher', roles: [], comingSoon: true },
      ],
    },
    {
      label: 'Catalog',
      roles: ['ADMIN', 'MERCHANDISER'],
      children: [
        { path: 'catalogs', label: 'Catalogs',
          roles: ['ADMIN', 'MERCHANDISER', 'CATALOG_MANAGER'] },
        { path: 'products', label: 'Products', roles: ['ADMIN', 'MERCHANDISER'] },
        { path: 'categories', label: 'Categories', roles: ['ADMIN', 'MERCHANDISER'] },
        { path: 'publications', label: 'Publications', roles: ['ADMIN', 'MERCHANDISER'] },
        { path: 'search', label: 'Search index', roles: ['ADMIN', 'MERCHANDISER'] },
      ],
    },
    {
      // What a customer pays and how: prices, tax, discounts and the ways to
      // pay. Gathered here rather than spread across Base Commerce and
      // Marketing, so one node answers "where do I change what this costs".
      // Routes are unchanged — only where each leaf sits in the tree moved —
      // so bookmarks and deep links still work.
      label: 'Price settings',
      roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'],
      children: [
        { path: 'prices', label: 'Prices', roles: ['ADMIN', 'MERCHANDISER'] },
        { path: 'tax', label: 'Tax', roles: ['ADMIN', 'MERCHANDISER'] },
        // Discounts: a promotion is the rule, a coupon is a code that redeems one.
        { path: 'promotions', label: 'Promotions', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] },
        { path: 'coupons', label: 'Coupons', roles: ['ADMIN', 'MERCHANDISER', 'MARKETING_MANAGER'] },
        // No screen yet: payment methods are configured per website and per
        // market, from inside each website's own page. Shown disabled, like the
        // other planned nodes, rather than as a link that goes nowhere. Admin
        // only, because that is store administration — and so a role with no
        // pricing access does not see a "Price settings" node holding nothing
        // but a placeholder.
        { label: 'Payment modes', roles: ['ADMIN'], comingSoon: true },
      ],
    },
    {
      label: 'Content',
      roles: ['ADMIN', 'SUPER_ADMIN', 'CONTENT_MANAGER'],
      children: [
        { path: 'cms/pages', label: 'Pages', roles: ['ADMIN', 'SUPER_ADMIN', 'CONTENT_MANAGER'] },
      ],
    },
    {
      label: 'Media',
      roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'],
      children: [
        { path: 'media', label: 'Media Library',
          roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER', 'CATALOG_MANAGER', 'CONTENT_MANAGER', 'MERCHANDISER'] },
        { path: 'media/configuration', label: 'Media Settings', roles: ['ADMIN', 'SUPER_ADMIN', 'MEDIA_MANAGER'] },
      ],
    },
    {
      label: 'Base Commerce',
      roles: ['ADMIN', 'MERCHANDISER', 'INVENTORY', 'FINANCE_MANAGER', 'REPORT_VIEWER'],
      children: [
        { path: 'stores', label: 'Base Store', roles: ['ADMIN'] },
        { path: 'markets', label: 'Markets', roles: ['ADMIN'] },
        { path: 'warehouses', label: 'Warehouses', roles: ['ADMIN', 'INVENTORY'] },
        { path: 'stock', label: 'Stock', roles: ['ADMIN', 'INVENTORY'] },
        { path: 'price-rules', label: 'Pricing rules', roles: ['ADMIN', 'MERCHANDISER'] },
        { path: 'price-overrides', label: 'Negotiated prices', roles: ['ADMIN', 'MERCHANDISER'] },
        { path: 'reports', label: 'Reports', roles: ['ADMIN', 'MERCHANDISER', 'FINANCE_MANAGER', 'REPORT_VIEWER'] },
        { path: 'audit', label: 'Audit trail', roles: ['ADMIN'] },
      ],
    },
  ];

  // Which group labels are expanded — starts with whichever group contains
  // the page you land on, exactly like a Hybris explorer tree opens to show
  // your current location rather than starting fully collapsed.
  protected readonly expanded = signal<ReadonlySet<string>>(this.groupsContaining(this.router.url));

  constructor() {
    this.router.events.pipe(filter((e): e is NavigationEnd => e instanceof NavigationEnd))
      .subscribe(e => this.expandGroupsContaining(e.urlAfterRedirects));
  }

  protected toggle(label: string): void {
    const next = new Set(this.expanded());
    if (next.has(label)) next.delete(label); else next.add(label);
    this.expanded.set(next);
  }

  protected isExpanded(label: string): boolean {
    return this.expanded().has(label);
  }

  // An empty roles list means "any signed-in operator" — Dashboard's own
  // case — not "nobody"; `has()` with no arguments is vacuously false. A
  // group is never checked against its own roles: it's visible exactly when
  // at least one child survives this same filter, so removing a role from a
  // leaf can never leave a hollow, childless group showing in the tree.
  protected visibleNav(): readonly NavItem[] {
    return this.filterVisible(this.nav);
  }

  protected visibleChildren(item: NavItem): readonly NavItem[] {
    return this.filterVisible(item.children ?? []);
  }

  private filterVisible(items: readonly NavItem[]): readonly NavItem[] {
    return items.filter(item => item.children
      ? this.filterVisible(item.children).length > 0
      : item.roles.length === 0 || this.auth.has(...item.roles));
  }

  private groupsContaining(url: string): ReadonlySet<string> {
    const labels = this.nav
      .filter(item => item.children?.some(child => child.path && url.startsWith('/' + child.path)))
      .map(item => item.label);
    return new Set(labels);
  }

  private expandGroupsContaining(url: string): void {
    const toOpen = this.groupsContaining(url);
    if (toOpen.size === 0) return;
    const next = new Set(this.expanded());
    toOpen.forEach(label => next.add(label));
    this.expanded.set(next);
  }
}
