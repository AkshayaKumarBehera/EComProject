import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection, Component } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideLocationMocks } from '@angular/common/testing';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { SearchBoxComponent } from './search-box';
import { SearchApi, Suggestion } from '../../features/search/search.api';
import { adoptTestStore } from '../../core/store-context.fixture';

/**
 * The header type-ahead.
 *
 * <p>What is worth testing here is restraint, not display: the box must not ask
 * the server a question on every keystroke, must not show the answer to a
 * question the customer has already typed past, and must not fire at all on a
 * fragment too short for the index to match.
 */
@Component({ selector: 'app-host', imports: [SearchBoxComponent], template: '<app-search-box />' })
class HostComponent {}

describe('search box', () => {

  const suggestions = (): Suggestion[] => [
    { value: 'Chikankari cotton kurta', hits: 3, imageUrl: null },
    { value: 'Anarkali kurta', hits: 1, imageUrl: null },
  ];

  let api: { suggest: ReturnType<typeof vi.fn> };

  const open = async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([
          { path: 'in', component: HostComponent },
          { path: 'in/search', component: HostComponent },
          { path: 'in/p/:code', component: HostComponent },
        ]),
        provideLocationMocks(),
        { provide: SearchApi, useValue: api },
      ],
    });
    adoptTestStore();
    const harness = await RouterTestingHarness.create('/in');
    await harness.fixture.whenStable();
    return harness;
  };

  const el = (harness: RouterTestingHarness) => harness.fixture.nativeElement as HTMLElement;
  const field = (harness: RouterTestingHarness) => el(harness).querySelector<HTMLInputElement>('#q')!;

  /**
   * Lets Angular finish.
   *
   * <p>Timers are faked here to control the debounce, and the zoneless
   * scheduler uses timers of its own — so stability has to be driven forward
   * rather than merely awaited, or the wait never ends.
   */
  const settle = async (harness: RouterTestingHarness) => {
    await vi.advanceTimersByTimeAsync(1);
    await harness.fixture.whenStable();
  };

  /** Types, then waits past the debounce for the request it should provoke. */
  const type = async (harness: RouterTestingHarness, value: string) => {
    const input = field(harness);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await vi.advanceTimersByTimeAsync(250);
    await harness.fixture.whenStable();
  };

  beforeEach(() => {
    vi.useFakeTimers();
    api = { suggest: vi.fn(async () => suggestions()) };
  });

  // Spec files share one environment per worker (isolate is false), so fake
  // timers left on here hang every later spec that awaits a real timer — on
  // CI's two cores, that was most of the suite.
  afterEach(() => { vi.useRealTimers(); });

  it('says nothing until there is enough to match on', async () => {
    const harness = await open();

    await type(harness, 'ku');

    // Two letters match most of the catalogue, so the list would be noise and
    // the query would scan for it. The server refuses the same request too.
    expect(api.suggest).not.toHaveBeenCalled();
    expect(el(harness).querySelector('.suggestions')).toBeNull();
  });

  it('asks once for a burst of typing, not once per letter', async () => {
    const harness = await open();
    const input = field(harness);

    for (const value of ['kur', 'kurt', 'kurta']) {
      input.value = value;
      input.dispatchEvent(new Event('input'));
      await vi.advanceTimersByTimeAsync(50);   // still mid-burst
    }
    await vi.advanceTimersByTimeAsync(250);
    await harness.fixture.whenStable();

    expect(api.suggest).toHaveBeenCalledTimes(1);
    expect(api.suggest).toHaveBeenCalledWith('kurta', 8);
  });

  it('fires three letters in, before a word is finished', async () => {
    const harness = await open();
    await type(harness, 'kur');

    // The whole point of the separate endpoint: a full-text search returns
    // nothing for "kur", so a type-ahead built on it would stay empty until the
    // customer had typed the word the list was meant to save them typing.
    expect(api.suggest).toHaveBeenCalledWith('kur', 8);
    expect(el(harness).querySelectorAll('.suggestions li').length).toBeGreaterThan(1);
  });

  it('shows each phrase with what it would find', async () => {
    const harness = await open();
    await type(harness, 'kurta');

    const rows = el(harness).querySelectorAll('.suggestions li');
    expect(rows).toHaveLength(3);                    // two suggestions plus "search for"
    expect(rows[0].textContent).toContain('Chikankari cotton kurta');
    // One result and forty are different offers; without the count they look alike.
    expect(rows[0].textContent).toContain('3');
  });

  it('searches for the phrase that was chosen, not the fragment typed', async () => {
    const harness = await open();
    await type(harness, 'kur');

    el(harness).querySelector<HTMLElement>('.suggestions li')!.click();
    await settle(harness);

    const url = TestBed.inject(Router).url;
    expect(url).toContain('/in/search');
    expect(decodeURIComponent(url)).toContain('q=Chikankari cotton kurta');
  });

  it('walks the list with the arrow keys and opens on Enter', async () => {
    const harness = await open();
    await type(harness, 'kurta');
    const input = field(harness);

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    await settle(harness);
    expect(input.getAttribute('aria-activedescendant')).toBe('suggestion-1');

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
    await settle(harness);
    expect(decodeURIComponent(TestBed.inject(Router).url)).toContain('q=Anarkali kurta');
  });

  it('closes on Escape without losing what was typed', async () => {
    const harness = await open();
    await type(harness, 'kurta');

    field(harness).dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    await settle(harness);

    expect(el(harness).querySelector('.suggestions')).toBeNull();
    expect(field(harness).value).toBe('kurta');
  });

  it('ignores an answer the customer has already typed past', async () => {
    const slow: Suggestion[] = [{ value: 'Stale kurta', hits: 1, imageUrl: null }];
    const fresh: Suggestion[] = [{ value: 'Fresh saree', hits: 1, imageUrl: null }];

    let release: (value: Suggestion[]) => void = () => {};
    api.suggest
      .mockImplementationOnce(() => new Promise<Suggestion[]>(resolve => { release = resolve; }))
      .mockImplementationOnce(async () => fresh);

    const harness = await open();
    await type(harness, 'kurta');    // first lookup, still in flight
    await type(harness, 'saree');    // second lookup resolves immediately

    release(slow);                   // the stale answer lands last
    await settle(harness);

    expect(el(harness).querySelector('.suggestions')?.textContent).toContain('Fresh saree');
    expect(el(harness).querySelector('.suggestions')?.textContent).not.toContain('Stale kurta');
  });

  it('falls back to the search page when the lookup fails', async () => {
    api.suggest.mockRejectedValue(new Error('down'));
    const harness = await open();
    await type(harness, 'kurta');

    expect(el(harness).querySelector('.suggestions')).toBeNull();

    // The type-ahead is an accelerator; losing it must not cost the search.
    el(harness).querySelector<HTMLFormElement>('form.search')!
      .dispatchEvent(new Event('submit'));
    await settle(harness);
    expect(TestBed.inject(Router).url).toContain('/in/search?q=kurta');
  });
});
