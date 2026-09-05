import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach } from 'vitest';
import { MegaMenuComponent } from './mega-menu';
import { CategoryNode } from '../../../core/catalog.models';

/**
 * The main navigation.
 *
 * <p>The behaviour worth pinning is that every level stays a real link. A menu
 * whose top level only opens a panel strands touch users and hides half the
 * taxonomy from search — and it is an easy regression, because it looks correct
 * with a mouse.
 */
describe('mega menu', () => {

  const node = (code: string, name: string, children: CategoryNode[] = []): CategoryNode =>
    ({ id: code, code, name, path: `/${code}`, productCount: 0, children });

  const tree: CategoryNode[] = [
    node('women', 'Women', [
      node('women-clothing', 'Clothing', [node('kurtas', 'Kurtas'), node('sarees', 'Sarees')]),
      node('women-accessories', 'Accessories', [node('bags', 'Bags')]),
    ]),
    node('sale', 'Sale'),
  ];

  const render = () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
    const fixture = TestBed.createComponent(MegaMenuComponent);
    fixture.componentRef.setInput('tree', tree);
    fixture.componentRef.setInput('marketPrefix', 'in');
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('renders every department as a followable link', () => {
    const el = render().nativeElement as HTMLElement;
    const hrefs = [...el.querySelectorAll('a.top')].map(a => a.getAttribute('href'));

    expect(hrefs).toEqual(['/in/c/women', '/in/c/sale']);
  });

  it('carries the market prefix into every link', () => {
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

    (fixture.componentInstance as unknown as { open: { set: (v: string) => void } })
      .open.set('women');
    fixture.detectChanges();

    expect(el.querySelectorAll('.panel')).toHaveLength(1);
  });

  it('makes group headings links too, not just labels', () => {
    const fixture = render();
    (fixture.componentInstance as unknown as { open: { set: (v: string) => void } })
      .open.set('women');
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const headings = [...el.querySelectorAll('.group h3 a')].map(a => a.getAttribute('href'));

    // "Clothing" is a real category someone may want wholesale.
    expect(headings).toContain('/in/c/women-clothing');
  });

  it('links every leaf in the open department', () => {
    const fixture = render();
    (fixture.componentInstance as unknown as { open: { set: (v: string) => void } })
      .open.set('women');
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const leaves = [...el.querySelectorAll('.group li a')].map(a => a.textContent!.trim());

    expect(leaves).toEqual(['Kurtas', 'Sarees', 'Bags']);
  });
});
