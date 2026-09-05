import { Component, ChangeDetectionStrategy, inject, signal, computed, viewChild, ElementRef, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { Router } from '@angular/router';
import { StoreContextService } from '../../core/store-context';
import { SearchApi, Suggestion } from '../../features/search/search.api';

/**
 * The header search field, with a type-ahead.
 *
 * <p>Backed by the index's own suggestion query, which matches on prefix and
 * substring rather than on whole words. That is the difference between a list
 * that appears at "kur" and one that waits until "kurta" — by which point the
 * customer has typed the thing the list was meant to save them typing.
 *
 * <p>Three characters before the first request, and one request per pause in
 * typing rather than one per keystroke. A type-ahead that fires on every letter
 * sends five requests to answer one question, and the answers arrive out of
 * order.
 */
@Component({
  selector: 'app-search-box',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './search-box.html',
  styleUrl: './search-box.scss',
})
export class SearchBoxComponent {

  /** Below this the index has nothing useful to match on. */
  private static readonly MIN_TERM = 3;
  private static readonly DEBOUNCE_MS = 200;
  private static readonly MAX_SUGGESTIONS = 8;

  private readonly api = inject(SearchApi);
  private readonly router = inject(Router);
  private readonly context = inject(StoreContextService);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  protected readonly term = signal('');
  protected readonly suggestions = signal<readonly Suggestion[]>([]);
  protected readonly open = signal(false);

  /** Which row the keyboard is on; -1 means the input itself. */
  protected readonly active = signal(-1);

  private readonly query = viewChild<ElementRef<HTMLInputElement>>('query');

  private timer: ReturnType<typeof setTimeout> | null = null;
  private request = 0;

  /**
   * The field is the source of truth on submit, not the signal.
   *
   * <p>The signal only updates on an `input` event, and plenty of things fill a
   * search box without firing one — browser autofill and password managers
   * among them. Submitting the signal would then search for nothing while the
   * customer looks at a field with their query in it.
   */
  private currentTerm(): string {
    return (this.query()?.nativeElement.value ?? this.term()).trim();
  }

  /** The rows the keyboard can reach: every suggestion, plus "see all". */
  private readonly rowCount = computed(() =>
    this.suggestions().length ? this.suggestions().length + 1 : 0);

  protected readonly activeId = computed(() =>
    this.active() >= 0 ? `suggestion-${this.active()}` : null);

  protected readonly showing = computed(() => this.open() && this.suggestions().length > 0);

  protected onInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.term.set(value);
    this.active.set(-1);

    if (this.timer) clearTimeout(this.timer);
    if (value.trim().length < SearchBoxComponent.MIN_TERM) {
      this.suggestions.set([]);
      this.open.set(false);
      return;
    }
    // Browser-only: there is nothing to type into during a server render, and a
    // pending timer would hold the renderer open.
    if (!this.isBrowser) return;
    this.timer = setTimeout(() => void this.lookup(value.trim()),
      SearchBoxComponent.DEBOUNCE_MS);
  }

  private async lookup(term: string): Promise<void> {
    const token = ++this.request;
    try {
      const found = await this.api.suggest(term, SearchBoxComponent.MAX_SUGGESTIONS);
      // A later keystroke owns the list now; this answer is to an old question.
      if (token !== this.request) return;

      this.suggestions.set(found);
      this.open.set(found.length > 0);
    } catch {
      // A failed lookup closes the list rather than showing a stale one. The
      // customer can still submit the search itself.
      if (token === this.request) { this.suggestions.set([]); this.open.set(false); }
    }
  }

  protected onKey(event: KeyboardEvent): void {
    if (event.key === 'Escape') { this.close(); return; }
    if (!this.showing()) return;

    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();   // otherwise the caret jumps to the end of the field
      const step = event.key === 'ArrowDown' ? 1 : -1;
      const count = this.rowCount();
      const next = this.active() + step;
      this.active.set(next < -1 ? count - 1 : next >= count ? -1 : next);
      return;
    }

    if (event.key === 'Enter' && this.active() >= 0) {
      event.preventDefault();
      const picked = this.suggestions()[this.active()];
      if (picked) this.choose(picked); else this.runSearch(this.currentTerm());
    }
  }

  /**
   * Searches for the phrase the customer picked.
   *
   * <p>A suggestion is a phrase, not a product — "Kurtas" is a category and a
   * brand name matches a range — so this runs the search rather than guessing
   * at a single item behind it.
   */
  protected choose(suggestion: Suggestion): void {
    this.runSearch(suggestion.value);
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.active() >= 0) {
      const picked = this.suggestions()[this.active()];
      if (picked) { this.choose(picked); return; }
    }
    this.runSearch(this.currentTerm());
  }

  protected seeAll(): void { this.runSearch(this.currentTerm()); }

  private runSearch(term: string): void {
    const query = term.trim();
    if (!query) return;   // an empty search is not a question
    this.close();
    void this.router.navigate([this.context.market().urlPrefix, 'search'],
      { queryParams: { q: query } });
  }

  /** Closes only when focus has genuinely left the box, not when it moves inside it. */
  protected onFocusOut(event: FocusEvent): void {
    const box = event.currentTarget as HTMLElement;
    const next = event.relatedTarget as Node | null;
    if (!next || !box.contains(next)) this.close();
  }

  protected reopen(): void {
    if (this.suggestions().length) this.open.set(true);
  }

  private close(): void {
    this.open.set(false);
    this.active.set(-1);
  }

}
