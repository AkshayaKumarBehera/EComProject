import { TestBed } from '@angular/core/testing';
import { Component, provideZonelessChangeDetection } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { BackofficeShellComponent } from './shell.component';
import { StaffAuthStore } from '../auth/staff-auth.store';
import { EnvironmentApi } from '../shared/top-bar/environment.api';

/** A stand-in route target — only its URL matters to the tests below, never its content. */
@Component({ selector: 'app-blank', template: '' })
class BlankPageComponent {}

/** The explorer-tree sidebar: role-based visibility, and the Media group specifically. */
describe('backoffice shell navigation tree', () => {

  let auth: { has: ReturnType<typeof vi.fn>; profile: ReturnType<typeof vi.fn>; signOut: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    auth = {
      has: vi.fn(() => false),
      profile: vi.fn(() => ({ displayName: 'Test Operator', email: 'test@example.com', roles: [] })),
      signOut: vi.fn(() => Promise.resolve()),
    };
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([{ path: '**', component: BlankPageComponent }]),
        { provide: StaffAuthStore, useValue: auth },
        { provide: EnvironmentApi, useValue: { current: () => Promise.resolve({ name: 'test' }) } },
      ],
    });
  });

  const build = async () => {
    const fixture = TestBed.createComponent(BackofficeShellComponent);
    await fixture.whenStable();
    return fixture;
  };

  it('always shows Dashboard, an empty-roles item, regardless of role', async () => {
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { visibleNav(): { label: string }[] };

    expect(component.visibleNav().map(i => i.label)).toContain('Dashboard');
  });

  it('hides the Media group entirely when no role grants either of its children', async () => {
    auth.has.mockReturnValue(false);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { visibleNav(): { label: string }[] };

    expect(component.visibleNav().map(i => i.label)).not.toContain('Media');
  });

  it('shows the Media group with only the child a MEDIA_MANAGER-less merchandiser can reach', async () => {
    auth.has.mockImplementation((...roles: string[]) => roles.includes('MERCHANDISER'));
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string; children?: unknown[] }[];
      visibleChildren(item: unknown): { label: string }[];
    };

    const media = component.visibleNav().find(i => i.label === 'Media')!;
    expect(media).toBeTruthy();
    expect(component.visibleChildren(media).map(c => c.label)).toEqual(['Media Library']);
  });

  it('shows both Media children for a full ADMIN', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string }[];
      visibleChildren(item: unknown): { label: string }[];
    };

    const media = component.visibleNav().find(i => i.label === 'Media')!;
    expect(component.visibleChildren(media).map(c => c.label)).toEqual(['Media Library', 'Media Settings']);
  });

  it('starts collapsed for a group unrelated to the current route', async () => {
    auth.has.mockReturnValue(true);
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/dashboard');
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { isExpanded(label: string): boolean };

    expect(component.isExpanded('Media')).toBe(false);
  });

  it('starts expanded when landing directly on a page inside the Media group', async () => {
    auth.has.mockReturnValue(true);
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/media/configuration');
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { isExpanded(label: string): boolean };

    expect(component.isExpanded('Media')).toBe(true);
  });

  it('toggle flips a group open and closed', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      toggle(label: string): void; isExpanded(label: string): boolean;
    };

    expect(component.isExpanded('Media')).toBe(false);
    component.toggle('Media');
    expect(component.isExpanded('Media')).toBe(true);
    component.toggle('Media');
    expect(component.isExpanded('Media')).toBe(false);
  });

  it('always includes the coming-soon B2B Customer placeholder in the Customers group', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string }[];
      visibleChildren(item: unknown): { label: string; comingSoon?: boolean; path?: string }[];
    };

    const customers = component.visibleNav().find(i => i.label === 'Customers')!;
    const children = component.visibleChildren(customers);
    expect(children.map(c => c.label)).toEqual(['B2B Customer', 'B2C Customer', 'Employee']);
    const b2b = children.find(c => c.label === 'B2B Customer')!;
    expect(b2b.comingSoon).toBe(true);
    expect(b2b.path).toBeUndefined();
  });

  it('groups Catalogs, Products, Categories, Publications and Search index under Catalog', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string }[];
      visibleChildren(item: unknown): { label: string }[];
    };

    const catalog = component.visibleNav().find(i => i.label === 'Catalog')!;
    expect(component.visibleChildren(catalog).map(c => c.label))
      .toEqual(['Catalogs', 'Products', 'Categories', 'Publications', 'Search index']);
  });

  it('groups Base Store, Markets, Warehouses, Stock, pricing rules, Reports and Audit trail under Base Commerce', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string }[];
      visibleChildren(item: unknown): { label: string }[];
    };

    const baseCommerce = component.visibleNav().find(i => i.label === 'Base Commerce')!;
    expect(component.visibleChildren(baseCommerce).map(c => c.label))
      .toEqual(['Base Store', 'Markets', 'Warehouses', 'Stock',
               'Pricing rules', 'Negotiated prices', 'Reports', 'Audit trail']);
  });

  it('groups Orders, Carts and Returns under Sales', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string }[];
      visibleChildren(item: unknown): { label: string }[];
    };

    const sales = component.visibleNav().find(i => i.label === 'Sales')!;
    expect(component.visibleChildren(sales).map(c => c.label)).toEqual(['Orders', 'Carts', 'Returns']);
  });

  it('groups Reviews and the coming-soon Voucher under Marketing', async () => {
    auth.has.mockReturnValue(true);
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      visibleNav(): { label: string }[];
      visibleChildren(item: unknown): { label: string; comingSoon?: boolean }[];
    };

    const marketing = component.visibleNav().find(i => i.label === 'Marketing')!;
    const children = component.visibleChildren(marketing);
    expect(children.map(c => c.label)).toEqual(['Reviews', 'Voucher']);
    expect(children.find(c => c.label === 'Voucher')?.comingSoon).toBe(true);
  });

  // ------------------------------------------------------------ Price settings

  type Tree = {
    visibleNav(): { label: string }[];
    visibleChildren(item: unknown): { label: string; path?: string; comingSoon?: boolean }[];
    isExpanded(label: string): boolean;
  };

  /** Signs in as an operator holding exactly these roles. */
  const asRoles = (...held: string[]) =>
    auth.has.mockImplementation((...wanted: string[]) => wanted.some(r => held.includes(r)));

  const priceSettings = (component: Tree) =>
    component.visibleNav().find(i => i.label === 'Price settings');

  it('gathers Prices, Tax, Promotions, Coupons and Payment modes under Price settings', async () => {
    auth.has.mockReturnValue(true);
    const component = (await build()).componentInstance as unknown as Tree;

    expect(component.visibleChildren(priceSettings(component)!).map(c => c.label))
      .toEqual(['Prices', 'Tax', 'Promotions', 'Coupons', 'Payment modes']);
  });

  it('keeps every route where it was: only the grouping moved', async () => {
    auth.has.mockReturnValue(true);
    const component = (await build()).componentInstance as unknown as Tree;

    const paths = Object.fromEntries(component.visibleChildren(priceSettings(component)!)
      .map(c => [c.label, c.path]));
    expect(paths).toEqual({ Prices: 'prices', Tax: 'tax', Promotions: 'promotions',
                            Coupons: 'coupons', 'Payment modes': undefined });
  });

  it('marks Payment modes as coming soon, with nowhere to send anyone', async () => {
    auth.has.mockReturnValue(true);
    const component = (await build()).componentInstance as unknown as Tree;

    const payment = component.visibleChildren(priceSettings(component)!)
      .find(c => c.label === 'Payment modes')!;
    expect(payment.comingSoon).toBe(true);
    expect(payment.path).toBeUndefined();
  });

  it('shows a merchandiser prices, tax, promotions and coupons — not the admin-only placeholder', async () => {
    asRoles('MERCHANDISER');
    const component = (await build()).componentInstance as unknown as Tree;

    expect(component.visibleChildren(priceSettings(component)!).map(c => c.label))
      .toEqual(['Prices', 'Tax', 'Promotions', 'Coupons']);
  });

  it('shows a marketing manager only the discount screens', async () => {
    asRoles('MARKETING_MANAGER');
    const component = (await build()).componentInstance as unknown as Tree;

    expect(component.visibleChildren(priceSettings(component)!).map(c => c.label))
      .toEqual(['Promotions', 'Coupons']);
  });

  it('hides Price settings from a role with no access to any of it', async () => {
    asRoles('CUSTOMER_SERVICE');
    const component = (await build()).componentInstance as unknown as Tree;

    expect(priceSettings(component)).toBeUndefined();
  });

  it.each([
    ['/prices', 'Price settings'], ['/tax', 'Price settings'],
    ['/promotions/new', 'Price settings'], ['/coupons/summer', 'Price settings'],
    ['/stores', 'Base Commerce'], ['/reviews', 'Marketing'],
  ])('opens the group that now holds %s: %s', async (url, group) => {
    auth.has.mockReturnValue(true);
    await TestBed.inject(Router).navigateByUrl(url);
    const component = (await build()).componentInstance as unknown as Tree;

    expect(component.isExpanded(group)).toBe(true);
    expect(['Price settings', 'Base Commerce', 'Marketing'].filter(g => g !== group)
      .some(other => component.isExpanded(other))).toBe(false);
  });
});
