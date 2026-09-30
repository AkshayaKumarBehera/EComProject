import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, Component } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideLocationMocks } from '@angular/common/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, it, expect, beforeEach } from 'vitest';
import { SiteHeaderComponent } from './site-header';
import { adoptTestStore } from '../../core/store-context.fixture';

/**
 * The header search box.
 *
 * <p>This exists because the field spent its whole life wired to
 * {@code preventDefault()}: it looked like a search box, it accepted typing, and
 * it discarded every query. Nothing about that is visible in a screenshot, and
 * search is the first thing a shopper reaches for when they already know the
 * garment word they want.
 */
@Component({ selector: 'app-host', imports: [SiteHeaderComponent], template: '<app-site-header />' })
class HostComponent {}

describe('site header — search', () => {

  const open = async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([
          { path: 'in', component: HostComponent },
          { path: 'in/search', component: HostComponent },
        ]),
        provideLocationMocks(),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    adoptTestStore();
    const harness = await RouterTestingHarness.create('/in');
    await harness.fixture.whenStable();
    return harness;
  };

  const submit = async (harness: RouterTestingHarness, term: string) => {
    const el = harness.fixture.nativeElement as HTMLElement;
    const form = el.querySelector<HTMLFormElement>('form.search')!;
    form.querySelector<HTMLInputElement>('#q')!.value = term;
    form.dispatchEvent(new Event('submit'));
    await harness.fixture.whenStable();
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('takes the shopper to the results for what they typed', async () => {
    const harness = await open();

    await submit(harness, 'kurta');

    const url = TestBed.inject(Router).url;
    expect(url).toContain('/in/search');
    expect(url).toContain('q=kurta');
  });

  it('keeps the country/storefront scope, so the results page exists', async () => {
    const harness = await open();
    await submit(harness, 'saree');

    // Every route below the root is `:market/...`; a bare /search matches nothing.
    expect(TestBed.inject(Router).url).toMatch(/^\/in\/search/);
  });

  it('ignores an empty box rather than searching for nothing', async () => {
    const harness = await open();
    await submit(harness, '   ');

    // An empty search is not a question, and landing on a bare results page
    // reads as though the shop has nothing.
    expect(TestBed.inject(Router).url).toBe('/in');
  });
});
