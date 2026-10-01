import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { adoptTestStore } from '../../../core/store-context.fixture';
import { describe, it, expect, beforeEach } from 'vitest';
import { MegaMenuComponent } from './mega-menu';
import { NavItem } from '../../../core/navigation.models';

/**
 * The main navigation.
 *
 * <p>The behaviour worth pinning is that every level stays a real link. A menu
 * whose top level only opens a panel strands touch users and hides half the
 * taxonomy from search — and it is an easy regression, because it looks correct
 * with a mouse.
 *
 * <p>Since the menu may also be published from the Backoffice, the other thing
 * worth pinning is that an external link leaves the storefront untouched while a
 * category link keeps the country/storefront scope.
 */
describe('mega menu', () => {

  const category = (code: string, label: string, children: NavItem[] = []): NavItem =>
    ({ key: code, label, target: { kind: 'category', code }, openInNewTab: false, children });

  const external = (key: string, label: string, url: string, newTab = false): NavItem =>
    ({ key, label, target: { kind: 'external', url }, openInNewTab: newTab, children: [] });

  const heading = (key: string, label: string, children: NavItem[] = []): NavItem =>
    ({ key, label, target: { kind: 'none' }, openInNewTab: false, children });

  const tree: NavItem[] = [
    category('women', 'Women', [
      category('women-clothing', 'Clothing', [category('kurtas', 'Kurtas'), category('sarees', 'Sarees')]),
      category('women-accessories', 'Accessories', [category('bags', 'Bags')]),
    ]),
    category('sale', 'Sale'),
  ];

  const render = (items: NavItem[] = tree) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()],
    });
    adoptTestStore();
    const fixture = TestBed.createComponent(MegaMenuComponent);
    fixture.componentRef.setInput('items', items);
    fixture.detectChanges();
    return fixture;
  };

  const openPanel = (fixture: ReturnType<typeof render>, key: string) => {
    (fixture.componentInstance as unknown as { open: { set: (v: string) => void } })
      .open.set(key);
    fixture.detectChanges();
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('renders every department as a followable link', () => {
    const el = render().nativeElement as HTMLElement;
    const hrefs = [...el.querySelectorAll('a.top')].map(a => a.getAttribute('href'));

    expect(hrefs).toEqual(['/in/c/women', '/in/c/sale']);
  });

  it('carries the country/storefront scope into every link', () => {
    const el = render().nativeElement as HTMLElement;
    const hrefs = [...el.querySelectorAll('a')].map(a => a.getAttribute('href'));

    // A link that dropped the prefix would silently move the customer to the
    // default market and change their currency.
    expect(hrefs.every(href => href!.startsWith('/in/'))).toBe(true);
  });

  it('renders the panel only for the open department', () => {
    const fixture = render();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.panel')).toHaveLength(0);

    openPanel(fixture, 'women');

    expect(el.querySelectorAll('.panel')).toHaveLength(1);
  });

  it('makes group headings links too, not just labels', () => {
    const fixture = render();
    openPanel(fixture, 'women');

    const el = fixture.nativeElement as HTMLElement;
    const headings = [...el.querySelectorAll('.group h3 a')].map(a => a.getAttribute('href'));

    // "Clothing" is a real category someone may want wholesale.
    expect(headings).toContain('/in/c/women-clothing');
  });

  it('links every leaf in the open department', () => {
    const fixture = render();
    openPanel(fixture, 'women');

    const el = fixture.nativeElement as HTMLElement;
    const leaves = [...el.querySelectorAll('.group li a')].map(a => a.textContent!.trim());

    expect(leaves).toEqual(['Kurtas', 'Sarees', 'Bags']);
  });

  it('leaves an external link exactly as the merchandiser wrote it', () => {
    const el = render([external('gift', 'Gifting', 'https://kala.example/gifting')])
      .nativeElement as HTMLElement;

    // Not prefixed with the market. It is not a page of this storefront.
    expect(el.querySelector('a.top')!.getAttribute('href'))
      .toBe('https://kala.example/gifting');
  });

  it('protects a new-tab link against reverse tabnabbing', () => {
    const el = render([external('jobs', 'Careers', 'https://jobs.example', true)])
      .nativeElement as HTMLElement;
    const link = el.querySelector('a.top')!;

    expect(link.getAttribute('target')).toBe('_blank');
    // Without this the opened page can navigate the storefront tab.
    expect(link.getAttribute('rel')).toBe('noopener noreferrer');
  });

  it('does not put target or rel on an ordinary link', () => {
    const link = (render().nativeElement as HTMLElement).querySelector('a.top')!;

    expect(link.getAttribute('target')).toBeNull();
    expect(link.getAttribute('rel')).toBeNull();
  });

  it('renders a heading as a button so the keyboard can open its panel', () => {
    const fixture = render([heading('collections', 'Collections', [category('festive', 'Festive')])]);
    const el = fixture.nativeElement as HTMLElement;

    // A heading links nowhere itself, but hover-only would strand every
    // keyboard and touch user under it.
    const button = el.querySelector('button.top')!;
    expect(button.textContent!.trim()).toBe('Collections');
    expect(el.querySelector('a.top')).toBeNull();

    (button as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(el.querySelectorAll('.panel')).toHaveLength(1);
    expect(el.querySelector('.group h3')!.textContent!.trim()).toBe('Festive');
  });

  it('styles sale apart wherever it came from', () => {
    const el = render().nativeElement as HTMLElement;
    const sale = [...el.querySelectorAll('a.top')].find(a => a.textContent!.trim() === 'Sale')!;

    expect(sale.classList.contains('sale')).toBe(true);
  });
});
